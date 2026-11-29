package io.github.ajilis.ccurestore.install

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import io.github.ajilis.ccurestore.data.CatalogConfig
import io.github.ajilis.ccurestore.data.toHex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest

/** Le fichier téléchargé ne correspond pas à l'empreinte publiée par le catalogue. */
class ConfigIntegrityException : Exception("Empreinte SHA-256 du fichier de configuration invalide")

/**
 * Fichiers de configuration proposés par le catalogue : téléchargement vérifié (SHA-256), puis
 * enregistrement dans Téléchargements, où l'application concernée peut l'importer avec son
 * propre sélecteur de fichiers (Android isole les applications : le store ne peut pas l'importer à sa place).
 */
class ConfigFiles(
    private val context: Context,
    private val http: OkHttpClient,
    private val catalogUrl: String,
) {
    suspend fun download(config: CatalogConfig): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(urlOf(catalogUrl, config)).header("Cache-Control", "no-cache").build()
        val call = http.newCall(request)
        coroutineContext[Job]?.invokeOnCompletion { cause -> if (cause != null) call.cancel() }
        val bytes = call.execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body.byteStream().use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                    if (out.size() > MAX_BYTES) throw IOException("Fichier de configuration trop gros")
                }
                out.toByteArray()
            }
        }
        verify(bytes, config.sha256)
        bytes
    }

    /** Android 10+ : enregistre dans Téléchargements, en remplaçant la version déjà enregistrée par le store. */
    @RequiresApi(Build.VERSION_CODES.Q)
    suspend fun saveToDownloads(fileName: String, bytes: ByteArray): Unit = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        // Le store ne voit que les fichiers qu'il a lui-même créés : on retrouve l'ancienne version.
        val existing = resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(fileName, "${Environment.DIRECTORY_DOWNLOADS}/"),
            null,
        )?.use { cursor -> if (cursor.moveToFirst()) ContentUris.withAppendedId(collection, cursor.getLong(0)) else null }
        if (existing != null) {
            resolver.openOutputStream(existing, "wt")?.use { it.write(bytes) }
                ?: throw IOException("Écriture impossible")
            return@withContext
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeTypeFor(fileName))
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: throw IOException("Création du fichier impossible")
        try {
            resolver.openOutputStream(uri, "w")?.use { it.write(bytes) } ?: throw IOException("Écriture impossible")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    /** Android 8–9 : écrit dans le document choisi par l'utilisateur (ACTION_CREATE_DOCUMENT). */
    suspend fun saveTo(uri: Uri, bytes: ByteArray): Unit = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
            ?: throw IOException("Écriture impossible")
    }

    companion object {
        const val MAX_BYTES = 5 * 1024 * 1024

        /** Adresse du fichier, résolue par rapport au catalogue et limitée au même serveur. */
        fun urlOf(catalogUrl: String, config: CatalogConfig): String {
            val base = catalogUrl.toHttpUrl()
            val url = base.resolve(config.path) ?: throw IOException("Chemin de configuration invalide")
            if (url.host != base.host || (base.scheme == "https" && url.scheme != "https")) {
                throw IOException("Configuration hors du catalogue refusée")
            }
            return url.toString()
        }

        fun verify(bytes: ByteArray, expectedSha256: String) {
            val actual = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
            if (expectedSha256.isBlank() || !actual.equals(expectedSha256, ignoreCase = true)) {
                throw ConfigIntegrityException()
            }
        }

        /**
         * Type MIME enregistré avec le fichier : les sélecteurs d'import filtrent dessus
         * (SpamBlocker n'affiche par exemple que application/gzip et application/octet-stream).
         */
        fun mimeTypeFor(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
            "gz" -> "application/gzip"
            "json" -> "application/json"
            "zip" -> "application/zip"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }
    }
}
