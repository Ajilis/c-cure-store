package io.github.ajilis.ccurestore

import io.github.ajilis.ccurestore.data.AssetSelector
import io.github.ajilis.ccurestore.data.CatalogAsset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetSelectorTest {

    private fun asset(name: String, abis: List<String> = emptyList(), inspected: Boolean = true, minSdk: Int? = 26, size: Long = 1) =
        CatalogAsset(
            name = name,
            url = "https://example.org/$name",
            size = size,
            packageName = if (inspected) "org.example" else null,
            abis = abis,
            minSdk = minSdk,
        )

    private val universal = asset("app-universal.apk", listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64"), size = 40)
    private val arm64 = asset("app-arm64-v8a.apk", listOf("arm64-v8a"), size = 15)
    private val arm32 = asset("app-armeabi-v7a.apk", listOf("armeabi-v7a"), size = 14)

    @Test
    fun prefersSplitApkForPrimaryAbi() {
        val chosen = AssetSelector.select(listOf(universal, arm32, arm64), listOf("arm64-v8a", "armeabi-v7a"), 34)
        assertEquals(arm64, chosen)
    }

    @Test
    fun fallsBackToSecondaryAbi() {
        val chosen = AssetSelector.select(listOf(arm32), listOf("arm64-v8a", "armeabi-v7a"), 34)
        assertEquals(arm32, chosen)
    }

    @Test
    fun usesUniversalWhenNoNativeCode() {
        val pure = asset("app-release.apk")
        assertEquals(pure, AssetSelector.select(listOf(pure), listOf("x86_64"), 34))
    }

    @Test
    fun respectsMinSdk() {
        val recent = asset("app-release.apk", minSdk = 35)
        assertNull(AssetSelector.select(listOf(recent), listOf("arm64-v8a"), 30))
    }

    @Test
    fun prefersVariantForMostRecentCompatibleAndroid() {
        val legacy = asset("AmneziaVPN_android9-10_arm64-v8a.apk", listOf("arm64-v8a"), minSdk = 28, size = 74)
        val modern = asset("AmneziaVPN_android11+_arm64-v8a.apk", listOf("arm64-v8a"), minSdk = 30, size = 75)
        assertEquals(modern, AssetSelector.select(listOf(legacy, modern), listOf("arm64-v8a"), 34))
        assertEquals(legacy, AssetSelector.select(listOf(legacy, modern), listOf("arm64-v8a"), 29))
    }

    @Test
    fun noCompatibleAbi() {
        assertNull(AssetSelector.select(listOf(arm32), listOf("x86_64"), 34))
    }

    @Test
    fun guessesAbiFromFileNameWhenNotInspected() {
        val a = asset("breezy-weather-arm64-v8a-v6.2.2_standard.apk", inspected = false)
        val u = asset("breezy-weather-v6.2.2_standard.apk", inspected = false)
        val x = asset("breezy-weather-x86-v6.2.2_standard.apk", inspected = false)
        val x64 = asset("breezy-weather-x86_64-v6.2.2_standard.apk", inspected = false)
        assertEquals(listOf("arm64-v8a"), AssetSelector.abisOf(a))
        assertEquals(emptyList<String>(), AssetSelector.abisOf(u))
        assertEquals(listOf("x86"), AssetSelector.abisOf(x))
        assertEquals(listOf("x86_64"), AssetSelector.abisOf(x64))
        assertEquals(a, AssetSelector.select(listOf(u, x, a, x64), listOf("arm64-v8a"), 34))
        assertEquals(u, AssetSelector.select(listOf(u, x, x64), listOf("arm64-v8a"), 34))
    }
}
