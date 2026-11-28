package io.github.ajilis.ccurestore.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

class InstalledAppsRepository(private val context: Context) {

    suspend fun load(packageNames: Collection<String>): Map<String, InstalledApp> =
        withContext(Dispatchers.IO) {
            packageNames.mapNotNull(::get).associateBy { it.packageName }
        }

    @Suppress("DEPRECATION")
    fun get(packageName: String): InstalledApp? = try {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(Signatures.flags().toLong()))
        } else {
            pm.getPackageInfo(packageName, Signatures.flags())
        }
        InstalledApp(
            packageName = packageName,
            versionName = info.versionName,
            versionCode = PackageInfoCompat.getLongVersionCode(info),
            signers = Signatures.of(info),
        )
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    fun launchIntent(packageName: String): Intent? =
        context.packageManager.getLaunchIntentForPackage(packageName)
}

object Signatures {
    @Suppress("DEPRECATION")
    fun flags(): Int =
        if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else PackageManager.GET_SIGNATURES

    @Suppress("DEPRECATION")
    fun of(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            val signing = info.signingInfo ?: return emptySet()
            if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        } else {
            info.signatures
        }
        return signatures.orEmpty().map { sha256(it.toByteArray()) }.toSet()
    }

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
}

fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
