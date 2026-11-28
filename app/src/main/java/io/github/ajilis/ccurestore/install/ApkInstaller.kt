package io.github.ajilis.ccurestore.install

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import io.github.ajilis.ccurestore.data.CatalogApp
import io.github.ajilis.ccurestore.data.CatalogAsset
import io.github.ajilis.ccurestore.data.InstalledApp
import io.github.ajilis.ccurestore.data.Signatures
import io.github.ajilis.ccurestore.install.ApkVerificationException.Reason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Installe un APK via l'API PackageInstaller (sessions), la méthode recommandée
 * pour les stores depuis Android 5. Le résultat arrive dans [InstallResultReceiver].
 */
class ApkInstaller(private val context: Context) {

    fun canRequestInstalls(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Écran système « Installer des applis inconnues » pour ce store. */
    fun unknownSourcesSettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())

    /**
     * Vérifie l'APK téléchargé avant de le confier au système :
     * bon nom de paquet, certificat épinglé dans la fiche, même développeur que la version installée.
     */
    fun verify(apk: File, app: CatalogApp, asset: CatalogAsset, installed: InstalledApp?) {
        val info = archiveInfo(apk) ?: throw ApkVerificationException(Reason.UNREADABLE)
        if (info.packageName != app.id) {
            throw ApkVerificationException(Reason.WRONG_PACKAGE, info.packageName)
        }
        val signers = Signatures.of(info)
        if (app.signingCertSha256.isNotEmpty()) {
            if (signers.isEmpty()) {
                // Certaines versions d'Android ne lisent pas la signature d'un APK non installé.
                // On accepte alors si le fichier est exactement celui que le catalogue a inspecté
                // (SHA-256 déjà vérifié au téléchargement) et que sa signature y était conforme.
                val catalogVerified = asset.sha256 != null && asset.signer in app.signingCertSha256
                if (!catalogVerified) throw ApkVerificationException(Reason.UNREADABLE)
            } else if (signers.none { it in app.signingCertSha256 }) {
                throw ApkVerificationException(Reason.UNEXPECTED_SIGNER)
            }
        }
        if (installed != null && installed.signers.isNotEmpty() && signers.isNotEmpty() &&
            signers.none { it in installed.signers }
        ) {
            throw ApkVerificationException(Reason.SIGNER_CHANGED)
        }
    }

    /** Lance la session d'installation et renvoie son identifiant. */
    suspend fun install(apk: File, packageName: String): Int = withContext(Dispatchers.IO) {
        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            setSize(apk.length())
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            if (Build.VERSION.SDK_INT >= 31) {
                // Mise à jour silencieuse quand le store est l'installateur d'origine ; sinon le système demande.
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                setPackageSource(PackageInstaller.PACKAGE_SOURCE_STORE)
            }
        }
        val sessionId = packageInstaller.createSession(params)
        try {
            packageInstaller.openSession(sessionId).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("base.apk", 0, apk.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                session.commit(InstallResultReceiver.statusReceiver(context, sessionId, packageName))
            }
        } catch (e: Exception) {
            runCatching { packageInstaller.abandonSession(sessionId) }
            throw e
        }
        sessionId
    }

    @Suppress("DEPRECATION")
    private fun archiveInfo(apk: File): PackageInfo? {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageArchiveInfo(apk.absolutePath, PackageManager.PackageInfoFlags.of(Signatures.flags().toLong()))
        } else {
            pm.getPackageArchiveInfo(apk.absolutePath, Signatures.flags())
        }
    }
}
