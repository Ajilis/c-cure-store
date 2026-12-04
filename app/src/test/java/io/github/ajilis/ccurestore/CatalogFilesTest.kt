package io.github.ajilis.ccurestore

import io.github.ajilis.ccurestore.data.CatalogConfig
import io.github.ajilis.ccurestore.install.CatalogFiles
import io.github.ajilis.ccurestore.install.FileIntegrityException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class CatalogFilesTest {
    private val catalog = "https://ajilis.github.io/c-cure-catalog/index.json"
    private fun config(path: String, sha256: String = ABC_SHA256) = CatalogConfig(path = path, fileName = "f.gz", sha256 = sha256)

    @Test
    fun resolvesPathAgainstCatalog() {
        assertEquals(
            "https://ajilis.github.io/c-cure-catalog/configs/a.b/reglages.gz",
            CatalogFiles.urlOf(catalog, config("configs/a.b/reglages.gz")),
        )
    }

    @Test(expected = IOException::class)
    fun refusesAnotherHost() {
        CatalogFiles.urlOf(catalog, config("https://exemple.org/reglages.gz"))
    }

    @Test(expected = IOException::class)
    fun refusesHttpDowngrade() {
        CatalogFiles.urlOf(catalog, config("http://ajilis.github.io/c-cure-catalog/configs/a.b/reglages.gz"))
    }

    @Test
    fun acceptsMatchingSha256() {
        CatalogFiles.verify("abc".toByteArray(), ABC_SHA256.uppercase())
    }

    @Test(expected = FileIntegrityException::class)
    fun rejectsAlteredFile() {
        CatalogFiles.verify("abd".toByteArray(), ABC_SHA256)
    }

    @Test(expected = FileIntegrityException::class)
    fun rejectsMissingSha256() {
        CatalogFiles.verify("abc".toByteArray(), "")
    }

    @Test
    fun gzipFilesKeepTheMimeTypeExpectedByImportPickers() {
        assertEquals("application/gzip", CatalogFiles.mimeTypeFor("SpamBlocker.THE-PHONE.gz"))
        assertEquals("application/json", CatalogFiles.mimeTypeFor("aegis.JSON"))
        assertEquals("application/octet-stream", CatalogFiles.mimeTypeFor("sans-extension"))
    }

    @Test
    fun wallpaperImagesAreSavedAsImages() {
        assertEquals("image/jpeg", CatalogFiles.mimeTypeFor("c-cure-systems.JPG"))
        assertEquals("image/png", CatalogFiles.mimeTypeFor("fond.png"))
        assertEquals("image/webp", CatalogFiles.mimeTypeFor("fond.webp"))
    }

    @Test
    fun resolvesWallpaperPreviewPath() {
        assertEquals(
            "https://ajilis.github.io/c-cure-catalog/wallpapers/c-cure-systems.preview.jpg",
            CatalogFiles.urlOf(catalog, "wallpapers/c-cure-systems.preview.jpg"),
        )
    }

    private companion object {
        const val ABC_SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    }
}
