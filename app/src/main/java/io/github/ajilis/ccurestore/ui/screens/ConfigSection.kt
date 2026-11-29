package io.github.ajilis.ccurestore.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.ui.AppItem
import io.github.ajilis.ccurestore.ui.ConfigTask
import io.github.ajilis.ccurestore.ui.components.AppActions
import io.github.ajilis.ccurestore.ui.components.Pill
import io.github.ajilis.ccurestore.ui.components.ProgressRing
import io.github.ajilis.ccurestore.ui.components.SectionHeader
import io.github.ajilis.ccurestore.ui.theme.Store

/** Fiche d'une application : fichier de configuration proposé par le catalogue. */
@Composable
internal fun ConfigSection(item: AppItem, actions: AppActions) {
    val config = item.app.config ?: return
    val colors = Store.colors
    val context = LocalContext.current
    SectionHeader(
        stringResource(R.string.section_config),
        actionLabel = stringResource(R.string.config_how),
        onAction = { actions.showConfigGuide(item.app.id) },
    )
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(colors.fill),
        ) {
            Icon(painterResource(R.drawable.ic_config), contentDescription = null, tint = colors.accent, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                config.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.config_default_title),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val size = config.size.takeIf { it > 0 }?.let { " · " + Formatter.formatShortFileSize(context, it) }.orEmpty()
            Text(
                config.fileName + size,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        when (item.configTask) {
            ConfigTask.Downloading -> ProgressRing(null, onCancel = null)
            is ConfigTask.Saved -> Pill(stringResource(R.string.config_again), onClick = { actions.installConfig(item) })
            null -> Pill(stringResource(R.string.config_install), onClick = { actions.installConfig(item) })
        }
    }
    config.description?.takeIf { it.isNotBlank() }?.let {
        Text(
            it,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.label,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
        )
    }
    if (item.installed == null) {
        Text(
            stringResource(R.string.config_requires_app, item.app.name),
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryLabel,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
        )
    }
    Spacer(Modifier.height(16.dp))
}

/** Guide d'import, affiché après l'enregistrement du fichier ou via « Comment l'importer ? ». */
@Composable
fun ConfigGuideDialog(item: AppItem, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val config = item.app.config ?: return
    val saved = item.configTask as? ConfigTask.Saved
    val installed = item.installed != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.config_guide_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (saved != null) {
                    Text(
                        stringResource(
                            if (saved.inDownloads) R.string.config_saved_downloads else R.string.config_saved_chosen,
                            saved.fileName,
                        ),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(stringResource(R.string.config_guide_intro, item.app.name))
                config.steps.forEachIndexed { index, step ->
                    Row {
                        Text("${index + 1}.", modifier = Modifier.width(24.dp))
                        Text(step, modifier = Modifier.weight(1f))
                    }
                }
                if (!installed) Text(stringResource(R.string.config_requires_app, item.app.name))
            }
        },
        confirmButton = {
            if (installed) {
                TextButton(onClick = { onDismiss(); onOpen() }) { Text(stringResource(R.string.config_open_app, item.app.name)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.config_close)) }
            }
        },
        dismissButton = if (installed) {
            { TextButton(onClick = onDismiss) { Text(stringResource(R.string.config_close)) } }
        } else null,
    )
}
