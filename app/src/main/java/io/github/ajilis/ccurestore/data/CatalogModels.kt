package io.github.ajilis.ccurestore.data

import kotlinx.serialization.Serializable

/**
 * Miroir de index.json produit par le dépôt c-cure-catalog (formatVersion 1).
 * Tous les champs ont une valeur par défaut : un champ ajouté ou absent côté catalogue
 * ne fait jamais planter l'application.
 */
@Serializable
data class Catalog(
    val formatVersion: Int = 1,
    val name: String = "",
    val generatedAt: String? = null,
    val apps: List<CatalogApp> = emptyList(),
    val wallpapers: List<CatalogWallpaper> = emptyList(),
)

/** Fond d'écran proposé par le catalogue (onglet Aujourd'hui). Chemins relatifs à l'adresse du catalogue. */
@Serializable
data class CatalogWallpaper(
    val id: String,
    val title: String,
    val description: String? = null,
    val path: String,
    val fileName: String,
    val size: Long = 0,
    val sha256: String = "",
    val width: Int = 0,
    val height: Int = 0,
    /** Aperçu léger (JPEG de 540 px de large). */
    val preview: String? = null,
)

@Serializable
data class CatalogApp(
    /** Nom de paquet Android. */
    val id: String,
    val name: String,
    val summary: String = "",
    val description: String = "",
    val categories: List<String> = emptyList(),
    val license: String? = null,
    val author: String? = null,
    /** propriétaire/nom du dépôt GitHub d'origine. */
    val repo: String,
    val repoUrl: String,
    val website: String? = null,
    val iconUrl: String? = null,
    val stars: Int? = null,
    val archived: Boolean = false,
    val antiFeatures: List<String> = emptyList(),
    /** Empreintes SHA-256 de certificat acceptées ; vide = pas d'épinglage. */
    val signingCertSha256: List<String> = emptyList(),
    val addedAt: String? = null,
    /** Fichier de configuration proposé avec l'application (bouton « Installer la configuration »). */
    val config: CatalogConfig? = null,
    /** null si le projet ne publie pas (encore) d'APK dans ses releases. */
    val release: CatalogRelease? = null,
)

@Serializable
data class CatalogConfig(
    /** Chemin relatif à l'adresse du catalogue (index.json), ex. configs/<id>/<fichier>. */
    val path: String,
    val fileName: String,
    val size: Long = 0,
    /** Obligatoire : le fichier est rejeté s'il ne correspond pas. */
    val sha256: String = "",
    val title: String? = null,
    val description: String? = null,
    /** Étapes d'import dans l'application, affichées après l'enregistrement. */
    val steps: List<String> = emptyList(),
)

@Serializable
data class CatalogRelease(
    val tag: String,
    val name: String? = null,
    val publishedAt: String? = null,
    val url: String? = null,
    val prerelease: Boolean = false,
    val notes: String = "",
    val assets: List<CatalogAsset> = emptyList(),
)

@Serializable
data class CatalogAsset(
    val name: String,
    /** Lien de téléchargement direct dans les releases du projet d'origine. */
    val url: String,
    val size: Long = 0,
    val sha256: String? = null,
    /** Champs suivants : null si le catalogue n'a pas pu inspecter l'APK. */
    val packageName: String? = null,
    val versionCode: Long? = null,
    val versionName: String? = null,
    val minSdk: Int? = null,
    /** ABI natives incluses ; vide = APK universel. */
    val abis: List<String> = emptyList(),
    val signer: String? = null,
)

val CatalogApp.displayVersion: String?
    get() = release?.assets?.firstNotNullOfOrNull { it.versionName } ?: release?.tag
