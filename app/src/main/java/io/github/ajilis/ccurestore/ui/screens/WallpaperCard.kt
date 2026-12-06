package io.github.ajilis.ccurestore.ui.screens

import android.os.Build
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import io.github.ajilis.ccurestore.BuildConfig
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.data.CatalogWallpaper
import io.github.ajilis.ccurestore.install.CatalogFiles
import io.github.ajilis.ccurestore.install.WallpaperTarget
import io.github.ajilis.ccurestore.ui.StyleSettings
import io.github.ajilis.ccurestore.ui.WallpaperTask
import io.github.ajilis.ccurestore.ui.components.AppActions
import io.github.ajilis.ccurestore.ui.components.Pill
import io.github.ajilis.ccurestore.ui.components.ProgressRing
import io.github.ajilis.ccurestore.ui.theme.Store

private fun catalogFileUrl(path: String): String =
    runCatching { CatalogFiles.urlOf(BuildConfig.CATALOG_URL, path) }.getOrDefault("")

/** Carte « Fond d'écran » de l'onglet Aujourd'hui : aperçu, enregistrement dans Photos, application. */
@Composable
internal fun WallpaperCard(wallpaper: CatalogWallpaper, task: WallpaperTask?, actions: AppActions) {
    val colors = Store.colors
    val context = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    var choosingTarget by rememberSaveable(wallpaper.id) { mutableStateOf(false) }
    var previewing by rememberSaveable(wallpaper.id) { mutableStateOf(false) }
    val previewUrl = remember(wallpaper) { catalogFileUrl(wallpaper.preview ?: wallpaper.path) }
    val ratio = if (wallpaper.width > 0 && wallpaper.height > 0) wallpaper.width.toFloat() / wallpaper.height else 9f / 19.5f

    Column(
        Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.16f))
            .clip(shape)
            .background(colors.card),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().height(300.dp).background(colors.fill),
        ) {
            val frame = RoundedCornerShape(18.dp)
            AsyncImage(
                model = previewUrl,
                contentDescription = stringResource(R.string.wallpaper_preview, wallpaper.title),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .height(260.dp)
                    .aspectRatio(ratio)
                    .shadow(16.dp, frame)
                    .clip(frame)
                    .background(Color(0xFF15191A))
                    .clickable { previewing = true },
            )
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 18.dp)) {
            Text(stringResource(R.string.wallpaper_eyebrow).uppercase(), style = MaterialTheme.typography.labelMedium, color = colors.accent)
            Text(wallpaper.title, style = MaterialTheme.typography.headlineMedium, color = colors.label)
            wallpaper.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.secondaryLabel, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            val details = buildList {
                if (wallpaper.width > 0 && wallpaper.height > 0) add("${wallpaper.width} × ${wallpaper.height}")
                if (wallpaper.size > 0) add(Formatter.formatShortFileSize(context, wallpaper.size))
            }.joinToString(" · ")
            if (details.isNotEmpty()) {
                Text(details, style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                if (task != null) {
                    ProgressRing(null, onCancel = null)
                } else {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Pill(stringResource(R.string.wallpaper_save), onClick = { actions.saveWallpaper(wallpaper) })
                        Spacer(Modifier.width(8.dp))
                    }
                    Pill(stringResource(R.string.wallpaper_apply), onClick = { choosingTarget = true }, filled = true)
                }
            }
        }
    }

    if (choosingTarget) {
        WallpaperTargetDialog(
            onChoose = { target -> choosingTarget = false; actions.applyWallpaper(wallpaper, target) },
            onDismiss = { choosingTarget = false },
        )
    }
    if (previewing) {
        WallpaperPreview(previewUrl, catalogFileUrl(wallpaper.path), wallpaper.title, onDismiss = { previewing = false })
    }
}

@Composable
private fun WallpaperTargetDialog(onChoose: (WallpaperTarget) -> Unit, onDismiss: () -> Unit) {
    val colors = Store.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wallpaper_apply_title)) },
        text = {
            Column {
                listOf(
                    WallpaperTarget.BOTH to R.string.wallpaper_target_both,
                    WallpaperTarget.HOME to R.string.wallpaper_target_home,
                    WallpaperTarget.LOCK to R.string.wallpaper_target_lock,
                ).forEach { (target, label) ->
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.accent,
                        modifier = Modifier.fillMaxWidth().clickable { onChoose(target) }.padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.wallpaper_cancel)) } },
    )
}

/** Aperçu plein écran, recadré comme sur le téléphone ; l'image complète remplace l'aperçu une fois chargée. */
@Composable
private fun WallpaperPreview(previewUrl: String, fullUrl: String, title: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable(onClick = onDismiss)) {
            AsyncImage(model = previewUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            AsyncImage(model = fullUrl, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Carte « Icônes à thème » : ouvre « Fond d'écran et style », où l'utilisateur active l'option. */
@Composable
internal fun ThemedIconsCard() {
    val colors = Store.colors
    val context = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.16f))
            .clip(shape)
            .background(colors.card)
            .padding(16.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(colors.fill),
        ) {
            Icon(painterResource(R.drawable.ic_themed_icons), contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.themed_icons_title), style = MaterialTheme.typography.titleMedium, color = colors.label)
            Text(stringResource(R.string.themed_icons_text), style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel)
        }
        Spacer(Modifier.width(12.dp))
        Pill(
            stringResource(R.string.themed_icons_action),
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !StyleSettings.open(context)) {
                    Toast.makeText(context, R.string.themed_icons_unavailable, Toast.LENGTH_LONG).show()
                }
            },
            filled = true,
        )
    }
}
