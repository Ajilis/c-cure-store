package io.github.ajilis.ccurestore.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

class UnsupportedCatalogException(val formatVersion: Int) :
    IOException("Format de catalogue $formatVersion non pris en charge")

/**
 * Télécharge index.json depuis GitHub Pages et en garde une copie locale
 * pour un démarrage instantané et une consultation hors ligne.
 */
class CatalogRepository(
    private val http: OkHttpClient,
    private val cacheFile: File,
    private val url: String,
) {
    suspend fun loadCached(): Catalog? = withContext(Dispatchers.IO) {
        if (!cacheFile.exists()) return@withContext null
        runCatching { decode(cacheFile.readText()) }.getOrNull()
    }

    suspend fun fetch(): Catalog = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body?.string() ?: throw IOException("Réponse vide")
            val catalog = decode(body)
            val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tmp.writeText(body)
            tmp.renameTo(cacheFile)
            catalog
        }
    }

    companion object {
        const val SUPPORTED_FORMAT = 1

        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
        }

        fun decode(text: String): Catalog {
            val catalog = json.decodeFromString(Catalog.serializer(), text)
            if (catalog.formatVersion > SUPPORTED_FORMAT) {
                throw UnsupportedCatalogException(catalog.formatVersion)
            }
            return catalog
        }
    }
}
