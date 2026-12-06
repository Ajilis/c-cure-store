package io.github.ajilis.ccurestore.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi

/**
 * Ouvre l'écran système « Fond d'écran et style », où se trouve l'option « Icônes à thème ».
 * Le store ne peut pas activer l'option lui-même : elle appartient au lanceur et seule
 * l'application système de personnalisation (autorisations privilégiées) peut la modifier.
 */
object StyleSettings {
    /** Sélecteurs de style connus : Pixel, puis AOSP (GrapheneOS…). */
    private val KNOWN_PICKERS = listOf("com.google.android.apps.wallpaper", "com.android.wallpaper")

    /** Les icônes à thème existent depuis Android 13. */
    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun open(context: Context): Boolean {
        val base = Intent(Intent.ACTION_SET_WALLPAPER)
            // Même ouverture que l'appui long sur l'écran d'accueil : l'écran de personnalisation complet.
            .putExtra("com.android.wallpaper.LAUNCH_SOURCE", "app_launched_launcher")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val systemPickers = context.packageManager
            .queryIntentActivities(
                Intent(Intent.ACTION_SET_WALLPAPER),
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_SYSTEM_ONLY.toLong()),
            )
            .map { it.activityInfo.packageName }
        val picker = KNOWN_PICKERS.firstOrNull { it in systemPickers } ?: systemPickers.firstOrNull()
        val attempts = listOfNotNull(
            picker?.let { Intent(base).setPackage(it) },
            Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        for (intent in attempts) {
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        return false
    }
}
