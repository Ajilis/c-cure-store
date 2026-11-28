package io.github.ajilis.ccurestore.data

/** Logique pure (sans Android) : testée dans src/test. */

enum class AppStatus {
    NOT_INSTALLED,
    UP_TO_DATE,
    UPDATE_AVAILABLE,

    /** Installée, mais impossible de comparer les versions. */
    INSTALLED,
}

object AssetSelector {
    /**
     * Choisit l'APK le plus adapté à l'appareil : d'abord celui qui cible l'ABI préférée
     * avec le moins d'ABI superflues (APK découpé), sinon un APK universel. À égalité,
     * la variante prévue pour la version d'Android la plus récente compatible l'emporte
     * (ex. « android11+ » plutôt que « android9-10 » sur un téléphone Android 14).
     */
    fun select(assets: List<CatalogAsset>, deviceAbis: List<String>, sdkInt: Int): CatalogAsset? {
        val compatible = assets.filter { (it.minSdk ?: 0) <= sdkInt }
        val preference = compareBy<CatalogAsset>({ abisOf(it).size }, { -(it.minSdk ?: 0) }, { it.size })
        for (abi in deviceAbis) {
            compatible
                .filter { abi in abisOf(it) }
                .minWithOrNull(preference)
                ?.let { return it }
        }
        return compatible.filter { abisOf(it).isEmpty() }.minWithOrNull(preference)
    }

    /** ABI réelles si le catalogue a inspecté l'APK, sinon déduites du nom du fichier. */
    fun abisOf(asset: CatalogAsset): List<String> =
        if (asset.abis.isNotEmpty() || asset.packageName != null) asset.abis else guessAbis(asset.name)

    fun guessAbis(fileName: String): List<String> {
        val n = fileName.lowercase()
        return buildList {
            if ("arm64" in n || "aarch64" in n) add("arm64-v8a")
            if ("armeabi" in n || "armv7" in n || ARM32.containsMatchIn(n)) add("armeabi-v7a")
            if ("x86_64" in n || "x86-64" in n || X64.containsMatchIn(n)) add("x86_64")
            if (X86.containsMatchIn(n)) add("x86")
        }
    }

    private val ARM32 = Regex("""(^|[-_.])arm([-_.]|$)""")
    private val X64 = Regex("""(^|[-_.])x64([-_.]|$)""")
    private val X86 = Regex("""x86(?![_-]64)""")
}

object Versions {
    fun normalize(version: String): String = version.trim().removePrefix("v").removePrefix("V")

    /** Compare deux numéros de version « humains » (1.10.2 > 1.9). */
    fun compare(a: String, b: String): Int {
        val pa = numbers(a)
        val pb = numbers(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrElse(i) { 0L }
            val y = pb.getOrElse(i) { 0L }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    private fun numbers(version: String): List<Long> {
        val core = normalize(version).substringBefore('-').substringBefore('+').substringBefore(' ')
        return Regex("""\d+""").findAll(core).map { it.value.toLongOrNull() ?: 0L }.toList()
    }
}

fun statusOf(app: CatalogApp, asset: CatalogAsset?, installed: InstalledApp?): AppStatus {
    if (installed == null) return AppStatus.NOT_INSTALLED
    if (asset == null) return AppStatus.INSTALLED

    val remoteName = asset.versionName ?: app.release?.tag
    val localName = installed.versionName
    if (remoteName != null && localName != null &&
        Versions.normalize(remoteName) == Versions.normalize(localName)
    ) {
        return AppStatus.UP_TO_DATE
    }
    asset.versionCode?.let { code ->
        return if (code > installed.versionCode) AppStatus.UPDATE_AVAILABLE else AppStatus.UP_TO_DATE
    }
    if (remoteName == null || localName == null) return AppStatus.INSTALLED
    return if (Versions.compare(remoteName, localName) > 0) AppStatus.UPDATE_AVAILABLE else AppStatus.UP_TO_DATE
}
