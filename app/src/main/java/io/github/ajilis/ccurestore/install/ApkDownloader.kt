package io.github.ajilis.ccurestore.install

import io.github.ajilis.ccurestore.data.CatalogAsset
import io.github.ajilis.ccurestore.data.toHex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Télécharge un APK depuis les releases GitHub du projet d'origine, en vérifiant son SHA-256. */
class ApkDownloader(
    private val http: OkHttpClient,
    private val directory: File,
) {
    suspend fun download(asset: CatalogAsset, fileName: String, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            directory.mkdirs()
            val target = File(directory, fileName)
            val partial = File(directory, "$fileName.part")
            val call = http.newCall(Request.Builder().url(asset.url).build())
            coroutineContext[Job]?.invokeOnCompletion { cause -> if (cause != null) call.cancel() }

            val digest = MessageDigest.getInstance("SHA-256")
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    val body = response.body ?: throw IOException("Réponse vide")
                    val total = body.contentLength().takeIf { it > 0 } ?: asset.size
                    body.byteStream().use { input ->
                        partial.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var done = 0L
                            var lastReported = 0L
                            while (true) {
                                ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                done += read
                                if (total > 0 && done - lastReported >= total / 100) {
                                    onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                                    lastReported = done
                                }
                            }
                        }
                    }
                }
                val sha256 = digest.digest().toHex()
                val expected = asset.sha256
                if (expected != null && !expected.equals(sha256, ignoreCase = true)) {
                    throw ApkVerificationException(ApkVerificationException.Reason.HASH_MISMATCH)
                }
                if (!partial.renameTo(target)) throw IOException("Impossible d'enregistrer l'APK")
                target
            } finally {
                partial.delete()
            }
        }

    fun delete(file: File?) {
        file?.delete()
    }

    /** Supprime les téléchargements laissés par une session précédente. */
    fun clearAll() {
        directory.listFiles()?.forEach { it.delete() }
    }
}
