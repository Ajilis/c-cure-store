package io.github.ajilis.ccurestore

import io.github.ajilis.ccurestore.data.CatalogConfig
import io.github.ajilis.ccurestore.install.ConfigFiles
import io.github.ajilis.ccurestore.install.ConfigIntegrityException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class ConfigFilesTest {
    private val catalog = "https://ajilis.github.io/c-cure-catalog/index.json"
    private fun config(path: String, sha256: String = ABC_SHA256) = CatalogConfig(path = path, fileName = "f.gz", sha256 = sha256)

    @Test
    fun resolvesPathAgainstCatalog() {
        assertEquals(
            "https://ajilis.github.io/c-cure-catalog/configs/a.b/reglages.gz",
            ConfigFiles.urlOf(catalog, config("configs/a.b/reglages.gz")),
        )
    }

    @Test(expected = IOException::class)
    fun refusesAnotherHost() {
        ConfigFiles.urlOf(catalog, config("https://exemple.org/reglages.gz"))
    }

    @Test(expected = IOException::class)
    fun refusesHttpDowngrade() {
        ConfigFiles.urlOf(catalog, config("http://ajilis.github.io/c-cure-catalog/configs/a.b/reglages.gz"))
    }

    @Test
    fun acceptsMatchingSha256() {
        ConfigFiles.verify("abc".toByteArray(), ABC_SHA256.uppercase())
    }

    @Test(expected = ConfigIntegrityException::class)
    fun rejectsAlteredFile() {
        ConfigFiles.verify("abd".toByteArray(), ABC_SHA256)
    }

    @Test(expected = ConfigIntegrityException::class)
    fun rejectsMissingSha256() {
        ConfigFiles.verify("abc".toByteArray(), "")
    }

    @Test
    fun gzipFilesKeepTheMimeTypeExpectedByImportPickers() {
        assertEquals("application/gzip", ConfigFiles.mimeTypeFor("SpamBlocker.THE-PHONE.gz"))
        assertEquals("application/json", ConfigFiles.mimeTypeFor("aegis.JSON"))
        assertEquals("application/octet-stream", ConfigFiles.mimeTypeFor("sans-extension"))
    }

    private companion object {
        const val ABC_SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    }
}
