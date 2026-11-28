package io.github.ajilis.ccurestore

import io.github.ajilis.ccurestore.data.CatalogRepository
import io.github.ajilis.ccurestore.data.UnsupportedCatalogException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contrat avec le dépôt c-cure-catalog : docs/index.sample.json doit toujours être lisible. */
class CatalogParsingTest {

    private fun sample(): String =
        requireNotNull(javaClass.classLoader?.getResource("index.sample.json")).readText()

    @Test
    fun parsesSampleIndex() {
        val catalog = CatalogRepository.decode(sample())
        val app = catalog.apps.single()
        assertEquals("org.fossify.gallery", app.id)
        assertEquals(4, app.release?.assets?.size)
        val arm64 = app.release!!.assets.first { it.abis == listOf("arm64-v8a") }
        assertEquals(52L, arm64.versionCode)
        assertNull(arm64.sha256)
    }

    @Test
    fun toleratesUnknownAndMissingFields() {
        val json = """{"formatVersion":1,"extra":true,"apps":[{"id":"a.b","name":"A","repo":"o/r",
            "repoUrl":"https://github.com/o/r","futureField":1,"abis":null,"release":null}]}"""
        val catalog = CatalogRepository.decode(json)
        assertEquals("A", catalog.apps.single().name)
        assertTrue(catalog.apps.single().categories.isEmpty())
    }

    @Test(expected = UnsupportedCatalogException::class)
    fun rejectsNewerFormat() {
        CatalogRepository.decode("""{"formatVersion":2,"apps":[]}""")
    }
}
