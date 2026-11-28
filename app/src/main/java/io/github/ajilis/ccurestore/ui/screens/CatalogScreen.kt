package io.github.ajilis.ccurestore.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.data.AppStatus
import io.github.ajilis.ccurestore.ui.AppFilter
import io.github.ajilis.ccurestore.ui.AppItem
import io.github.ajilis.ccurestore.ui.StoreUiState
import io.github.ajilis.ccurestore.ui.components.AppIcon
import io.github.ajilis.ccurestore.ui.components.StatusText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    state: StoreUiState,
    items: List<AppItem>,
    listState: LazyListState,
    snackbarHostState: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (AppFilter) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val visible = remember(items, state.query, state.filter, state.category) {
        filterItems(items, state.query, state.filter, state.category)
    }
    val updateCount = remember(items) { items.count { it.status == AppStatus.UPDATE_AVAILABLE } }
    val installedCount = remember(items) { items.count { it.installed != null } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.catalog?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(painterResource(R.drawable.ic_refresh), contentDescription = stringResource(R.string.action_refresh))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "search") {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                        trailingIcon = {
                            if (state.query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_clear))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                item(key = "filters") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    ) {
                        FilterChip(
                            selected = state.filter == AppFilter.ALL,
                            onClick = { onFilterChange(AppFilter.ALL) },
                            label = { Text(stringResource(R.string.filter_all)) },
                        )
                        FilterChip(
                            selected = state.filter == AppFilter.INSTALLED,
                            onClick = { onFilterChange(AppFilter.INSTALLED) },
                            label = { Text(stringResource(R.string.filter_installed, installedCount)) },
                        )
                        FilterChip(
                            selected = state.filter == AppFilter.UPDATES,
                            onClick = { onFilterChange(AppFilter.UPDATES) },
                            label = { Text(stringResource(R.string.filter_updates, updateCount)) },
                        )
                    }
                }
                if (state.categories.isNotEmpty()) {
                    item(key = "categories") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                        ) {
                            items(state.categories, key = { it }) { category ->
                                FilterChip(
                                    selected = state.category == category,
                                    onClick = { onCategoryChange(if (state.category == category) null else category) },
                                    label = { Text(category) },
                                )
                            }
                        }
                    }
                }
                state.error?.let { error ->
                    item(key = "error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                        ) {
                            Text(
                                error,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
                when {
                    state.isLoading && state.catalog == null -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    visible.isEmpty() && state.catalog != null -> item(key = "empty") {
                        Text(
                            stringResource(R.string.empty_results),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                        )
                    }
                }
                items(visible, key = { it.app.id }) { item ->
                    AppRow(item, onClick = { onOpen(item.app.id) })
                }
            }
        }
    }
}

@Composable
private fun AppRow(item: AppItem, onClick: () -> Unit) {
    ListItem(
        leadingContent = { AppIcon(item.app.iconUrl, 48.dp) },
        headlineContent = { Text(item.app.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column {
                Text(item.app.summary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                StatusText(item)
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

internal fun filterItems(items: List<AppItem>, query: String, filter: AppFilter, category: String?): List<AppItem> {
    val q = query.trim()
    return items.filter { item ->
        val app = item.app
        val matchesQuery = q.isEmpty() || app.name.contains(q, ignoreCase = true) ||
            app.summary.contains(q, ignoreCase = true) || app.id.contains(q, ignoreCase = true) ||
            (app.author?.contains(q, ignoreCase = true) ?: false)
        val matchesFilter = when (filter) {
            AppFilter.ALL -> true
            AppFilter.INSTALLED -> item.installed != null
            AppFilter.UPDATES -> item.status == AppStatus.UPDATE_AVAILABLE
        }
        val matchesCategory = category == null || category in app.categories
        matchesQuery && matchesFilter && matchesCategory
    }
}
