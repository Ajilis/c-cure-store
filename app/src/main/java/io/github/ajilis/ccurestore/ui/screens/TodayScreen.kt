package io.github.ajilis.ccurestore.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.data.displayVersion
import io.github.ajilis.ccurestore.ui.AppItem
import io.github.ajilis.ccurestore.ui.StoreUiState
import io.github.ajilis.ccurestore.ui.StyleSettings
import io.github.ajilis.ccurestore.ui.components.AppActions
import io.github.ajilis.ccurestore.ui.components.AppIcon
import io.github.ajilis.ccurestore.ui.components.GetButton
import io.github.ajilis.ccurestore.ui.components.IconShape
import io.github.ajilis.ccurestore.ui.components.LargeTitle
import io.github.ajilis.ccurestore.ui.components.tintFor
import io.github.ajilis.ccurestore.ui.theme.Store
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Onglet « Aujourd'hui » : grandes cartes mettant en avant les applications, les plus récentes d'abord. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: StoreUiState,
    items: List<AppItem>,
    actions: AppActions,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRefresh: () -> Unit,
) {
    val featured = remember(items) {
        items.sortedByDescending { it.app.release?.publishedAt.orEmpty() }
    }
    val today = remember {
        DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()).format(LocalDate.now())
    }
    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "title") { LargeTitle(stringResource(R.string.tab_today), eyebrow = today) }
            state.error?.let { error -> item(key = "error") { Notice(error) } }
            if (state.isLoading && state.catalog == null) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Store.colors.accent)
                    }
                }
            }
            items(state.catalog?.wallpapers.orEmpty(), key = { "wallpaper-" + it.id }) { wallpaper ->
                WallpaperCard(wallpaper, state.wallpaperTasks[wallpaper.id], actions)
            }
            if (StyleSettings.supported) {
                item(key = "themed-icons") { ThemedIconsCard() }
            }
            items(featured, key = { it.app.id }) { item -> FeaturedCard(item, actions) }
            item(key = "end") { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun FeaturedCard(item: AppItem, actions: AppActions) {
    val colors = Store.colors
    val app = item.app
    val shape = RoundedCornerShape(20.dp)
    val recent = remember(app.release?.publishedAt) { isRecent(app.release?.publishedAt) }
    val eyebrow = if (recent) stringResource(R.string.featured_new_version)
    else app.categories.firstOrNull() ?: stringResource(R.string.featured_app)
    Column(
        Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.16f))
            .clip(shape)
            .background(colors.card)
            .clickable { actions.show(app.id) },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().height(200.dp).background(tintFor(app.categories.firstOrNull() ?: app.id, colors.cardTints)),
        ) {
            AppIcon(app.iconUrl, 108.dp, Modifier.shadow(16.dp, IconShape))
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 18.dp)) {
            Text(eyebrow.uppercase(), style = MaterialTheme.typography.labelMedium, color = colors.accent)
            Text(app.name, style = MaterialTheme.typography.headlineMedium, color = colors.label)
            Text(
                app.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryLabel,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    app.author?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    app.displayVersion?.let {
                        Text(stringResource(R.string.version_label, it), style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel)
                    }
                }
                Spacer(Modifier.width(12.dp))
                GetButton(item, actions)
            }
        }
    }
}

@Composable
internal fun Notice(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Store.colors.label,
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Store.colors.fill)
            .padding(14.dp),
    )
}

private fun isRecent(iso: String?): Boolean = runCatching {
    Duration.between(Instant.parse(iso), Instant.now()).toDays() <= 30
}.getOrDefault(false)
