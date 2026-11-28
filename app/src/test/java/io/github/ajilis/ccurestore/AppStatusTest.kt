package io.github.ajilis.ccurestore

import io.github.ajilis.ccurestore.data.AppStatus
import io.github.ajilis.ccurestore.data.CatalogApp
import io.github.ajilis.ccurestore.data.CatalogAsset
import io.github.ajilis.ccurestore.data.CatalogRelease
import io.github.ajilis.ccurestore.data.InstalledApp
import io.github.ajilis.ccurestore.data.Versions
import io.github.ajilis.ccurestore.data.statusOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStatusTest {

    private fun app(tag: String = "v1.2.0") = CatalogApp(
        id = "org.example", name = "Example", repo = "o/r", repoUrl = "https://github.com/o/r",
        release = CatalogRelease(tag = tag),
    )

    private fun asset(code: Long?, name: String?) =
        CatalogAsset(name = "a.apk", url = "https://x/a.apk", versionCode = code, versionName = name)

    private fun installed(code: Long, name: String?) = InstalledApp("org.example", name, code, emptySet())

    @Test
    fun notInstalled() = assertEquals(AppStatus.NOT_INSTALLED, statusOf(app(), asset(10, "1.2.0"), null))

    @Test
    fun updateByVersionCode() =
        assertEquals(AppStatus.UPDATE_AVAILABLE, statusOf(app(), asset(11, "1.2.0"), installed(10, "1.1.0")))

    @Test
    fun sameVersionNameWinsOverAbiSpecificVersionCodes() =
        assertEquals(AppStatus.UP_TO_DATE, statusOf(app(), asset(52, "1.14.3"), installed(50, "1.14.3")))

    @Test
    fun fallsBackToTagComparison() {
        assertEquals(AppStatus.UPDATE_AVAILABLE, statusOf(app("v1.10.0"), asset(null, null), installed(5, "1.9.2")))
        assertEquals(AppStatus.UP_TO_DATE, statusOf(app("v1.9.2"), asset(null, null), installed(5, "1.9.2")))
    }

    @Test
    fun installedWithoutAsset() =
        assertEquals(AppStatus.INSTALLED, statusOf(app(), null, installed(5, "1.0")))

    @Test
    fun versionComparison() {
        assertTrue(Versions.compare("1.10.0", "1.9.9") > 0)
        assertTrue(Versions.compare("v2.0", "2.0.0") == 0)
        assertTrue(Versions.compare("0.29.3", "0.29.3-beta") == 0)
        assertTrue(Versions.compare("4.5.9", "4.5.10") < 0)
    }
}
