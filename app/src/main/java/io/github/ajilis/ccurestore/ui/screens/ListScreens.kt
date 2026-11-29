package io.github.ajilis.ccurestore.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ajilis.ccurestore.BuildConfig
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.data.AppStatus
import io.github.ajilis.ccurestore.ui.AppItem
import io.github.ajilis.ccurestore.ui.StoreUiState
import io.github.ajilis.ccurestore.ui.components.AppActions
import io.github.ajilis.ccurestore.ui.components.AppRow
import io.github.ajilis.ccurestore.ui.components.LargeTitle
import io.github.ajilis.ccurestore.ui.components.SectionHeader
import io.github.ajilis.ccurestore.ui.theme.Store
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Onglet « Applications » : une section par catégorie. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(
    state: StoreUiState,
    items: List<AppItem>,
    actions: AppActions,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRefresh: () -> Unit,
) {
    val sections = remember(items) {
        val categories = items.flatMap { it.app.categories }.distinct().sorted()
        val grouped = categories.map { category -> category to items.filter { category in it.app.categories } }
        val other = items.filter { it.app.categories.isEmpty() }
        if (other.isEmpty()) grouped else grouped + ("" to other)
    }
    PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
            item(key = "title") { LargeTitle(stringResource(R.string.tab_apps)) }
            sections.forEach { (category, apps) ->
                item(key = "h-$category") {
                    SectionHeader(category.ifEmpty { stringResource(R.string.category_other) })
                }
                itemsIndexed(apps, key = { _, it -> "$category-${it.app.id}" }) { index, item ->
                    AppRow(item, actions, showDivider = index < apps.lastIndex)
                }
                item(key = "s-$category") { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

/** Onglet « Mises à jour » : mises à jour disponibles, puis applications installées. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesScreen(
    state: StoreUiState,
    items: List<AppItem>,
    actions: AppActions,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRefresh: () -> Unit,
) {
    val updates = remember(items) { items.filter { it.status == AppStatus.UPDATE_AVAILABLE } }
    val installed = remember(items) { items.filter { it.installed != null && it.status != AppStatus.UPDATE_AVAILABLE } }
    PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
            item(key = "title") { LargeTitle(stringResource(R.string.tab_updates)) }
            item(key = "h-updates") {
                SectionHeader(
                    stringResource(R.string.updates_available),
                    actionLabel = if (updates.size > 1) stringResource(R.string.update_all) else null,
                    onAction = { updates.forEach(actions.install) },
                )
            }
            if (updates.isEmpty()) {
                item(key = "none") { EmptyLine(stringResource(R.string.updates_none)) }
            } else {
                itemsIndexed(updates, key = { _, it -> "u-${it.app.id}" }) { index, item ->
                    AppRow(item, actions, showDivider = index < updates.lastIndex)
                }
            }
            item(key = "h-installed") {
                Column {
                    Spacer(Modifier.height(12.dp))
                    SectionHeader(stringResource(R.string.updates_installed))
                }
            }
            if (installed.isEmpty()) {
                item(key = "none-installed") { EmptyLine(stringResource(R.string.installed_none)) }
            } else {
                itemsIndexed(installed, key = { _, it -> "i-${it.app.id}" }) { index, item ->
                    AppRow(item, actions, showDivider = index < installed.lastIndex)
                }
            }
            item(key = "about") { AboutFooter(state.catalog?.generatedAt) }
        }
    }
}

/** Onglet « Recherche » : champ de recherche, catégories quand il est vide, résultats sinon. */
@Composable
fun SearchScreen(
    state: StoreUiState,
    items: List<AppItem>,
    actions: AppActions,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String?) -> Unit,
) {
    val colors = Store.colors
    val results = remember(items, state.query, state.category) { filterItems(items, state.query, state.category) }
    val counts = remember(items) { items.flatMap { it.app.categories }.groupingBy { it }.eachCount().toSortedMap() }
    LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        item(key = "title") { LargeTitle(stringResource(R.string.tab_search)) }
        item(key = "field") { SearchField(state.query, onQueryChange) }
        val browsing = state.query.isBlank() && state.category == null
        if (browsing) {
            item(key = "h-categories") {
                Column {
                    Spacer(Modifier.height(8.dp))
                    SectionHeader(stringResource(R.string.search_categories))
                }
            }
            val entries = counts.entries.toList()
            itemsIndexed(entries, key = { _, e -> "c-${e.key}" }) { index, (category, count) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onCategoryChange(category) }.padding(start = 20.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 13.dp)) {
                            Text(category, style = MaterialTheme.typography.bodyLarge, color = colors.accent, modifier = Modifier.weight(1f))
                            Text("$count", style = MaterialTheme.typography.bodyLarge, color = colors.secondaryLabel)
                            Icon(
                                painterResource(R.drawable.ic_chevron_right),
                                contentDescription = null,
                                tint = colors.separator,
                                modifier = Modifier.padding(start = 6.dp, end = 14.dp).size(20.dp),
                            )
                        }
                        if (index < entries.lastIndex) HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
                    }
                }
            }
        } else {
            state.category?.let { category ->
                item(key = "category") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(start = 20.dp, top = 12.dp, bottom = 4.dp)
                            .clip(CircleShape)
                            .background(colors.fill)
                            .clickable { onCategoryChange(null) }
                            .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        Text(category, style = MaterialTheme.typography.labelLarge, color = colors.accent)
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.action_clear),
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            if (results.isEmpty()) {
                item(key = "empty") { EmptyLine(stringResource(R.string.empty_results)) }
            }
            itemsIndexed(results, key = { _, it -> "r-${it.app.id}" }) { index, item ->
                AppRow(item, actions, showDivider = index < results.lastIndex)
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val colors = Store.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(colors.fill)
            .padding(horizontal = 10.dp),
    ) {
        Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = colors.secondaryLabel, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.label),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(stringResource(R.string.search_hint), style = MaterialTheme.typography.bodyLarge, color = colors.secondaryLabel)
                    }
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(18.dp).clip(CircleShape).background(colors.secondaryLabel).clickable { onQueryChange("") },
            ) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.action_clear),
                    tint = colors.fill,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

/** Version du store et date du catalogue, en bas de l'onglet « Mises à jour ». */
@Composable
private fun AboutFooter(generatedAt: String?) {
    val colors = Store.colors
    val catalogDate = remember(generatedAt) {
        generatedAt?.let {
            runCatching {
                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                    .withZone(ZoneId.systemDefault())
                    .format(Instant.parse(it))
            }.getOrNull()
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(top = 36.dp, bottom = 24.dp, start = 20.dp, end = 20.dp),
    ) {
        Text(
            stringResource(R.string.about_version, stringResource(R.string.app_name), BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryLabel,
        )
        catalogDate?.let {
            Text(stringResource(R.string.about_catalog, it), style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel)
        }
    }
}

@Composable
private fun EmptyLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Store.colors.secondaryLabel,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
    )
}

internal fun filterItems(items: List<AppItem>, query: String, category: String?): List<AppItem> {
    val q = query.trim()
    return items.filter { item ->
        val app = item.app
        val matchesQuery = q.isEmpty() || app.name.contains(q, ignoreCase = true) ||
            app.summary.contains(q, ignoreCase = true) || app.id.contains(q, ignoreCase = true) ||
            (app.author?.contains(q, ignoreCase = true) ?: false)
        matchesQuery && (category == null || category in app.categories)
    }
}
