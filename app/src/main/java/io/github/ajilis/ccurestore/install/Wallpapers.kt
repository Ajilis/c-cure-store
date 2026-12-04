package io.github.ajilis.ccurestore.install

import android.app.WallpaperManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

/** Où appliquer un fond d'écran. */
enum class WallpaperTarget(val flags: Int) {
    HOME(WallpaperManager.FLAG_SYSTEM),
    LOCK(WallpaperManager.FLAG_LOCK),
    BOTH(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

/** Le téléphone (ou sa politique de gestion) interdit de changer le fond d'écran. */
class WallpaperNotAllowedException : Exception("Changement de fond d'écran non autorisé")

/** Applique un fond d'écran directement (permission SET_WALLPAPER, accordée à l'installation). */
class Wallpapers(private val context: Context) {
    suspend fun apply(bytes: ByteArray, target: WallpaperTarget): Unit = withContext(Dispatchers.IO) {
        val manager = WallpaperManager.getInstance(context)
        if (!manager.isWallpaperSupported || !manager.isSetWallpaperAllowed) throw WallpaperNotAllowedException()
        // Pas de zone de recadrage : le système centre l'image sur l'écran.
        ByteArrayInputStream(bytes).use { manager.setStream(it, null, true, target.flags) }
    }
}
