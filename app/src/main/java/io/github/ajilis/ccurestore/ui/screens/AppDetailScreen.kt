package io.github.ajilis.ccurestore.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.data.Formatting
import io.github.ajilis.ccurestore.data.ReleaseNotes
import io.github.ajilis.ccurestore.data.displayVersion
import io.github.ajilis.ccurestore.ui.AppItem
import io.github.ajilis.ccurestore.ui.components.AppActions
import io.github.ajilis.ccurestore.ui.components.AppIcon
import io.github.ajilis.ccurestore.ui.components.ExpandableText
import io.github.ajilis.ccurestore.ui.components.GetButton
import io.github.ajilis.ccurestore.ui.components.SectionHeader
import io.github.ajilis.ccurestore.ui.components.antiFeatureLabel
import io.github.ajilis.ccurestore.ui.theme.Store
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private data class Stat(val caption: String, val value: String, val detail: String)

@Composable
fun AppDetailScreen(
    item: AppItem?,
    backLabel: String,
    actions: AppActions,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val colors = Store.colors
    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(start = 6.dp, top = 4.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onBack)
                .padding(end = 10.dp),
        ) {
            Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = null, tint = colors.accent, modifier = Modifier.size(32.dp))
            Text(backLabel, style = MaterialTheme.typography.bodyLarge, color = colors.accent)
        }
        if (item == null) {
            Text(stringResource(R.string.app_not_found), color = colors.secondaryLabel, modifier = Modifier.padding(20.dp))
            return@Column
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = contentPadding.calculateBottomPadding() + 24.dp),
        ) {
            Header(item, actions)
            Stats(item)
            Warnings(item)
            ConfigSection(item, actions)
            ReleaseSection(item, actions)
            if (item.app.description.isNotBlank()) {
                SectionHeader(stringResource(R.string.section_description))
                ExpandableText(item.app.description, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(Modifier.height(16.dp))
            }
            Information(item, actions)
            Footer(item)
        }
    }
}

@Composable
private fun Header(item: AppItem, actions: AppActions) {
    val colors = Store.colors
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp)) {
        AppIcon(item.app.iconUrl, 118.dp)
        Spacer(Modifier.width(16.dp))
        // Au moins la hauteur de l'icône, mais la colonne s'agrandit quand le texte est grand
        // (police agrandie dans les réglages du téléphone) : le bouton n'est jamais rogné.
        Column(Modifier.weight(1f).heightIn(min = 118.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(
                    item.app.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    item.app.summary.ifBlank { item.app.author.orEmpty() },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryLabel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GetButton(item, actions, filled = true, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun Stats(item: AppItem) {
    val colors = Store.colors
    val context = LocalContext.current
    val app = item.app
    val stats = buildList<Stat> {
        app.stars?.let {
            add(Stat(stringResource(R.string.stat_stars), Formatting.compactCount(it), stringResource(R.string.stat_stars_detail)))
        }
        app.displayVersion?.let { add(Stat(stringResource(R.string.stat_version), it, formatDate(app.release?.publishedAt).orEmpty())) }
        item.asset?.takeIf { it.size > 0 }?.let { asset ->
            val (value, unit) = Formatting.splitValueUnit(Formatter.formatShortFileSize(context, asset.size))
            add(Stat(stringResource(R.string.stat_size), value, unit))
        }
        item.asset?.minSdk?.let {
            add(Stat(stringResource(R.string.stat_compat), "${Formatting.androidVersion(it)}+", "Android"))
        }
        app.license?.let { add(Stat(stringResource(R.string.stat_license), it, stringResource(R.string.stat_license_detail))) }
        app.categories.firstOrNull()?.let { add(Stat(stringResource(R.string.stat_category), it, "")) }
        app.author?.let { add(Stat(stringResource(R.string.stat_developer), it, "")) }
    }
    if (stats.isEmpty()) return
    Column {
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp, color = colors.separator)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 12.dp),
        ) {
            stats.forEachIndexed { index, stat ->
                if (index > 0) VerticalDivider(Modifier.height(40.dp), thickness = 0.5.dp, color = colors.separator)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.width(112.dp).padding(horizontal = 8.dp),
                ) {
                    Text(stat.caption.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.secondaryLabel, maxLines = 1)
                    Text(
                        stat.value,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.secondaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(stat.detail, style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun Warnings(item: AppItem) {
    val colors = Store.colors
    val messages = buildList {
        if (item.app.release == null) add(stringResource(R.string.warning_no_release))
        else if (item.asset == null) add(stringResource(R.string.no_compatible_apk))
        if (item.app.archived) add(stringResource(R.string.warning_archived))
        if (item.app.release?.prerelease == true) add(stringResource(R.string.warning_prerelease))
        item.app.antiFeatures.forEach { add(antiFeatureLabel(it)) }
    }
    if (messages.isEmpty()) return
    Row(
        Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.fill)
            .padding(14.dp),
    ) {
        Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = colors.warning, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            messages.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.label) }
        }
    }
}

@Composable
private fun ReleaseSection(item: AppItem, actions: AppActions) {
    val colors = Store.colors
    val release = item.app.release ?: return
    val notes = remember(release.notes) { ReleaseNotes.toPlainText(release.notes) }
    SectionHeader(
        stringResource(R.string.section_release_notes),
        actionLabel = stringResource(R.string.version_history),
        onAction = { actions.openUrl("${item.app.repoUrl}/releases") },
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Text(
            stringResource(R.string.version_label, item.app.displayVersion ?: release.tag),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryLabel,
            modifier = Modifier.weight(1f),
        )
        formatDate(release.publishedAt)?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.secondaryLabel)
        }
    }
    if (notes.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        ExpandableText(notes, collapsedLines = 4, modifier = Modifier.padding(horizontal = 20.dp))
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun Information(item: AppItem, actions: AppActions) {
    val colors = Store.colors
    val context = LocalContext.current
    val app = item.app
    SectionHeader(stringResource(R.string.info_title))
    val rows = buildList<Triple<String, String, (() -> Unit)?>> {
        app.author?.let { add(Triple(stringResource(R.string.stat_developer), it, null)) }
        item.asset?.takeIf { it.size > 0 }?.let {
            add(Triple(stringResource(R.string.stat_size), Formatter.formatShortFileSize(context, it.size), null))
        }
        if (app.categories.isNotEmpty()) add(Triple(stringResource(R.string.stat_category), app.categories.joinToString(", "), null))
        item.asset?.minSdk?.let {
            add(Triple(stringResource(R.string.stat_compat), stringResource(R.string.compat_value, Formatting.androidVersion(it)), null))
        }
        app.license?.let { add(Triple(stringResource(R.string.stat_license), it, null)) }
        item.installed?.versionName?.let { add(Triple(stringResource(R.string.detail_installed_version), it, null)) }
        add(Triple(stringResource(R.string.info_source), app.repo, { actions.openUrl(app.repoUrl) }))
        app.website?.let { url -> add(Triple(stringResource(R.string.link_website), url.removePrefix("https://").trimEnd('/'), { actions.openUrl(url) })) }
    }
    rows.forEachIndexed { index, (label, value, onClick) ->
        Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(start = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(end = 20.dp, top = 11.dp, bottom = 11.dp)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.secondaryLabel, modifier = Modifier.weight(0.42f))
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (onClick != null) colors.accent else colors.label,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.58f),
                )
            }
            if (index < rows.lastIndex) HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
        }
    }
    if (item.installed != null) {
        HorizontalDivider(Modifier.padding(start = 20.dp), thickness = 0.5.dp, color = colors.separator)
        Text(
            stringResource(R.string.action_uninstall),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.badge,
            modifier = Modifier.fillMaxWidth().clickable { actions.uninstall(app.id) }.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun Footer(item: AppItem) {
    val colors = Store.colors
    val pinned = item.app.signingCertSha256.firstOrNull()
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.footer_origin, item.app.repo), style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel)
        if (pinned != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_verified), contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.footer_pinned), style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel)
            }
            Text(
                pinned.chunked(2).joinToString(":").uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = colors.secondaryLabel,
            )
        }
    }
}

private fun formatDate(iso: String?): String? = iso?.let {
    runCatching {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()).format(Instant.parse(it))
    }.getOrNull()
}
