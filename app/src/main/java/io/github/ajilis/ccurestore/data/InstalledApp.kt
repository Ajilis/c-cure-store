package io.github.ajilis.ccurestore.data

/** Application présente sur l'appareil (quelle que soit sa source d'installation). */
data class InstalledApp(
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    /** SHA-256 des certificats de signature (y compris l'historique de rotation de clé). */
    val signers: Set<String>,
)
