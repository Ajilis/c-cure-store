package io.github.ajilis.ccurestore.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.data.AppStatus
import io.github.ajilis.ccurestore.data.ReleaseNotes
import io.github.ajilis.ccurestore.data.displayVersion
import io.github.ajilis.ccurestore.ui.AppItem
import io.github.ajilis.ccurestore.ui.Task
import io.github.ajilis.ccurestore.ui.components.AppIcon
import io.github.ajilis.ccurestore.ui.components.antiFeatureLabel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailScreen(
    item: AppItem?,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onInstall: (AppItem) -> Unit,
    onCancel: (String) -> Unit,
    onOpenApp: (String) -> Unit,
    onUninstall: (String) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item?.app?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (item == null) {
            Text(stringResource(R.string.app_not_found), modifier = Modifier.padding(padding).padding(24.dp))
            return@Scaffold
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Header(item)
            Actions(item, onInstall, onCancel, onOpenApp, onUninstall)
            Warnings(item)
            Details(item)
            Links(item)
            if (item.app.description.isNotBlank()) {
                Section(stringResource(R.string.section_description)) {
                    Text(item.app.description, style = MaterialTheme.typography.bodyMedium)
                }
            }
            item.app.release?.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                ReleaseNotesSection(notes)
            }
            Footer(item)
        }
    }
}

@Composable
private fun Header(item: AppItem) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppIcon(item.app.iconUrl, 72.dp)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(item.app.name, style = MaterialTheme.typography.headlineSmall)
            item.app.author?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                item.app.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Actions(
    item: AppItem,
    onInstall: (AppItem) -> Unit,
    onCancel: (String) -> Unit,
    onOpenApp: (String) -> Unit,
    onUninstall: (String) -> Unit,
) {
    val id = item.app.id
    when (val task = item.task) {
        is Task.Downloading -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val progress = task.progress
            if (progress == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.status_downloading), modifier = Modifier.weight(1f))
                TextButton(onClick = { onCancel(id) }) { Text(stringResource(R.string.action_cancel)) }
            }
        }
        Task.Installing, Task.AwaitingUser -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                stringResource(if (task == Task.Installing) R.string.status_installing else R.string.status_awaiting_user)
            )
        }
        null -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            if (item.installed != null) {
                OutlinedButton(onClick = { onUninstall(id) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_uninstall))
                }
            }
            when {
                item.status == AppStatus.UPDATE_AVAILABLE -> Button(onClick = { onInstall(item) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_update))
                }
                item.installed != null -> Button(onClick = { onOpenApp(id) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_open))
                }
                item.asset != null -> Button(onClick = { onInstall(item) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_install))
                }
            }
        }
    }
}

@Composable
private fun Warnings(item: AppItem) {
    val messages = buildList {
        if (item.app.release == null) add(stringResource(R.string.warning_no_release))
        else if (item.asset == null) add(stringResource(R.string.no_compatible_apk))
        if (item.app.archived) add(stringResource(R.string.warning_archived))
        if (item.app.release?.prerelease == true) add(stringResource(R.string.warning_prerelease))
        item.app.antiFeatures.forEach { add(antiFeatureLabel(it)) }
    }
    if (messages.isEmpty()) return
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(12.dp)) {
            Icon(
                painterResource(R.drawable.ic_warning),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                messages.forEach {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
    }
}

@Composable
private fun Details(item: AppItem) {
    val context = LocalContext.current
    val app = item.app
    val rows = buildList {
        app.displayVersion?.let { add(stringResource(R.string.detail_version) to it) }
        item.installed?.versionName?.let { add(stringResource(R.string.detail_installed_version) to it) }
        formatDate(app.release?.publishedAt)?.let { add(stringResource(R.string.detail_published) to it) }
        item.asset?.let { asset ->
            if (asset.size > 0) add(stringResource(R.string.detail_size) to Formatter.formatShortFileSize(context, asset.size))
        }
        app.license?.let { add(stringResource(R.string.detail_license) to it) }
        app.stars?.let { add(stringResource(R.string.detail_stars) to "%,d".format(it)) }
        if (app.categories.isNotEmpty()) add(stringResource(R.string.detail_categories) to app.categories.joinToString(" · "))
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HorizontalDivider()
        rows.forEach { (label, value) ->
            Row {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.4f),
                )
                Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.6f))
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun Links(item: AppItem) {
    val uriHandler = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { uriHandler.openUri(item.app.repoUrl) }, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_code), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.link_source, item.app.repo), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        item.app.release?.url?.let { url ->
            OutlinedButton(onClick = { uriHandler.openUri(url) }, modifier = Modifier.fillMaxWidth()) {
                Icon(painterResource(R.drawable.ic_open_in_new), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.link_release))
            }
        }
        item.app.website?.let { url ->
            OutlinedButton(onClick = { uriHandler.openUri(url) }, modifier = Modifier.fillMaxWidth()) {
                Icon(painterResource(R.drawable.ic_open_in_new), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.link_website))
            }
        }
    }
}

@Composable
private fun ReleaseNotesSection(notes: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val text = remember(notes) { ReleaseNotes.toPlainText(notes) }
    Section(stringResource(R.string.section_release_notes)) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (expanded) Int.MAX_VALUE else 8,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = { expanded = !expanded }) {
            Text(stringResource(if (expanded) R.string.action_show_less else R.string.action_show_more))
        }
    }
}

@Composable
private fun Footer(item: AppItem) {
    val pinned = item.app.signingCertSha256.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.footer_origin, item.app.repo),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (pinned != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(R.drawable.ic_verified),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.footer_pinned),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                pinned.chunked(2).joinToString(":").uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(24.dp))
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

private fun formatDate(iso: String?): String? = iso?.let {
    runCatching {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withZone(ZoneId.systemDefault())
            .format(Instant.parse(it))
    }.getOrNull()
}
