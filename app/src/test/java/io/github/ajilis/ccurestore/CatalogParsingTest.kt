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

    @Test
    fun parsesConfigFile() {
        val json = """{"formatVersion":1,"apps":[{"id":"a.b","name":"A","repo":"o/r","repoUrl":"https://github.com/o/r",
            "config":{"path":"configs/a.b/reglages.gz","fileName":"reglages.gz","size":3,
            "sha256":"ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad","title":null,
            "steps":["Ouvrez A","Importez le fichier"]}}]}"""
        val config = CatalogRepository.decode(json).apps.single().config!!
        assertEquals("configs/a.b/reglages.gz", config.path)
        assertEquals(listOf("Ouvrez A", "Importez le fichier"), config.steps)
        assertNull(config.title)
    }

    @Test
    fun parsesWallpapers() {
        val json = """{"formatVersion":1,"apps":[],"wallpapers":[{"id":"c-cure-systems","title":"C-Cure Systems",
            "description":null,"path":"wallpapers/c-cure-systems.jpg","fileName":"c-cure-systems.jpg","size":2400000,
            "sha256":"ab","width":1440,"height":3200,"preview":"wallpapers/c-cure-systems.preview.jpg","addedAt":"2026-12-04"}]}"""
        val wallpaper = CatalogRepository.decode(json).wallpapers.single()
        assertEquals("C-Cure Systems", wallpaper.title)
        assertEquals(1440 to 3200, wallpaper.width to wallpaper.height)
        assertEquals("wallpapers/c-cure-systems.preview.jpg", wallpaper.preview)
    }

    @Test
    fun catalogWithoutWallpapersStillParses() {
        assertEquals(emptyList<Any>(), CatalogRepository.decode("""{"formatVersion":1,"apps":[]}""").wallpapers)
    }

    @Test(expected = UnsupportedCatalogException::class)
    fun rejectsNewerFormat() {
        CatalogRepository.decode("""{"formatVersion":2,"apps":[]}""")
    }
}
