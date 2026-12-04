package io.github.ajilis.ccurestore.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.data.AppStatus
import io.github.ajilis.ccurestore.data.CatalogWallpaper
import io.github.ajilis.ccurestore.install.WallpaperTarget
import io.github.ajilis.ccurestore.ui.AppItem
import io.github.ajilis.ccurestore.ui.Task
import io.github.ajilis.ccurestore.ui.theme.Store

/** Actions disponibles sur une application, partagées par tous les écrans. */
@Immutable
class AppActions(
    val show: (String) -> Unit,
    val install: (AppItem) -> Unit,
    val cancel: (String) -> Unit,
    val open: (String) -> Unit,
    val uninstall: (String) -> Unit,
    val openUrl: (String) -> Unit,
    val installConfig: (AppItem) -> Unit = {},
    val showConfigGuide: (String) -> Unit = {},
    val applyWallpaper: (CatalogWallpaper, WallpaperTarget) -> Unit = { _, _ -> },
    val saveWallpaper: (CatalogWallpaper) -> Unit = {},
)

enum class StoreTab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    TODAY(R.string.tab_today, R.drawable.ic_tab_today),
    APPS(R.string.tab_apps, R.drawable.ic_tab_apps),
    UPDATES(R.string.tab_updates, R.drawable.ic_tab_updates),
    SEARCH(R.string.tab_search, R.drawable.ic_search),
}

/** Forme « squircle » des icônes d'application. */
val IconShape = RoundedCornerShape(percent = 22)

@Composable
fun AppIcon(url: String?, size: Dp, modifier: Modifier = Modifier) {
    val placeholder = painterResource(R.drawable.ic_app_placeholder)
    AsyncImage(
        model = url,
        contentDescription = null,
        placeholder = placeholder,
        error = placeholder,
        fallback = placeholder,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(IconShape)
            .background(Color.White)
            .border(0.5.dp, Store.colors.separator, IconShape),
    )
}

/** Bouton pilule : gris clair et texte bleu, ou plein (bleu, texte blanc) sur la fiche. */
@Composable
fun Pill(text: String, onClick: () -> Unit, filled: Boolean = false, modifier: Modifier = Modifier) {
    val colors = Store.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .background(if (filled) colors.accent else colors.fill)
            .clickable(onClick = onClick)
            .defaultMinSize(minWidth = if (filled) 96.dp else 76.dp, minHeight = 30.dp)
            .padding(horizontal = 16.dp, vertical = 5.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (filled) Color.White else colors.accent,
            maxLines = 1,
        )
    }
}

/** Anneau de progression avec un carré « arrêter » au centre (touché = annuler). */
@Composable
fun ProgressRing(progress: Float?, onCancel: (() -> Unit)?) {
    val colors = Store.colors
    val cancelLabel = stringResource(R.string.action_cancel)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .then(if (onCancel != null) Modifier.clickable(onClick = onCancel) else Modifier)
            .semantics { contentDescription = cancelLabel },
    ) {
        if (progress == null) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = colors.accent,
                trackColor = colors.fill,
                strokeWidth = 2.5.dp,
            )
        } else {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.size(28.dp),
                color = colors.accent,
                trackColor = colors.fill,
                strokeWidth = 2.5.dp,
            )
        }
        if (onCancel != null) {
            Box(Modifier.size(9.dp).background(colors.accent, RoundedCornerShape(2.dp)))
        }
    }
}

/** Obtenir / Mettre à jour / Ouvrir / Voir, ou progression si une tâche est en cours. */
@Composable
fun GetButton(item: AppItem, actions: AppActions, filled: Boolean = false, modifier: Modifier = Modifier) {
    val id = item.app.id
    when (val task = item.task) {
        is Task.Downloading -> ProgressRing(task.progress, onCancel = { actions.cancel(id) })
        Task.Installing, Task.AwaitingUser -> ProgressRing(null, onCancel = null)
        null -> {
            val label: String
            val onClick: () -> Unit
            when {
                item.status == AppStatus.UPDATE_AVAILABLE -> {
                    label = stringResource(R.string.action_update)
                    onClick = { actions.install(item) }
                }
                item.installed != null -> {
                    label = stringResource(R.string.action_open)
                    onClick = { actions.open(id) }
                }
                item.asset != null -> {
                    label = stringResource(R.string.action_get)
                    onClick = { actions.install(item) }
                }
                else -> {
                    label = stringResource(R.string.action_view)
                    onClick = { actions.show(id) }
                }
            }
            Pill(label, onClick, filled, modifier)
        }
    }
}

/** Ligne d'application : icône, nom, résumé, bouton ; séparateur aligné sur le texte. */
@Composable
fun AppRow(item: AppItem, actions: AppActions, showDivider: Boolean = true, iconSize: Dp = 62.dp) {
    val colors = Store.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { actions.show(item.app.id) }
            .padding(start = 20.dp),
    ) {
        AppIcon(item.app.iconUrl, iconSize)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 12.dp, bottom = 12.dp, end = 20.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        item.app.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = colors.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        item.app.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryLabel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                GetButton(item, actions)
            }
            if (showDivider) HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
        }
    }
}

/** Grand titre de page, avec une ligne au-dessus (date…) et un élément à droite facultatifs. */
@Composable
fun LargeTitle(title: String, eyebrow: String? = null, trailing: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp)) {
        if (eyebrow != null) {
            Text(eyebrow.uppercase(), style = MaterialTheme.typography.labelMedium, color = Store.colors.secondaryLabel)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.displaySmall, color = Store.colors.label, modifier = Modifier.weight(1f))
            trailing?.invoke()
        }
    }
}

/** En-tête de section : filet, titre en gras, lien bleu facultatif à droite. */
@Composable
fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    val colors = Store.colors
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp, color = colors.separator)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
        ) {
            // Titre sur une ligne : avec une grande police, il se termine par « … » au lieu d'être coupé en deux.
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.width(12.dp))
                Text(
                    actionLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.accent,
                    maxLines = 1,
                    modifier = Modifier.clickable(onClick = onAction),
                )
            }
        }
    }
}

/** Texte tronqué avec un lien « plus » pour l'afficher en entier. */
@Composable
fun ExpandableText(text: String, collapsedLines: Int = 4, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var overflowing by remember(text) { mutableStateOf(false) }
    Column(modifier) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = Store.colors.label,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflowing = it.hasVisualOverflow },
        )
        if (overflowing && !expanded) {
            Text(
                stringResource(R.string.action_more),
                style = MaterialTheme.typography.bodyMedium,
                color = Store.colors.accent,
                modifier = Modifier.align(Alignment.End).clickable { expanded = true },
            )
        }
    }
}

/** Barre d'onglets du bas, avec pastille rouge sur « Mises à jour ». */
@Composable
fun TabBar(selected: StoreTab, updates: Int, onSelect: (StoreTab) -> Unit) {
    val colors = Store.colors
    Column(Modifier.fillMaxWidth().background(colors.tabBar)) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
        // Hauteur fixe : les onglets remplissent la hauteur de la barre (fillMaxHeight).
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(56.dp)) {
            StoreTab.entries.forEach { tab ->
                val color = if (tab == selected) colors.accent else colors.secondaryLabel
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(tab) },
                ) {
                    Box {
                        Icon(painterResource(tab.icon), contentDescription = null, tint = color, modifier = Modifier.size(26.dp))
                        if (tab == StoreTab.UPDATES && updates > 0) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 9.dp, y = (-4).dp)
                                    .size(18.dp)
                                    .background(colors.badge, CircleShape),
                            ) {
                                Text("$updates", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(stringResource(tab.label), color = color, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

/** Libellé lisible d'un code d'avertissement (mêmes codes que F-Droid). */
@Composable
fun antiFeatureLabel(code: String): String = when (code) {
    "Ads" -> stringResource(R.string.af_ads)
    "Tracking" -> stringResource(R.string.af_tracking)
    "NonFreeNet" -> stringResource(R.string.af_nonfreenet)
    "NonFreeDep" -> stringResource(R.string.af_nonfreedep)
    "NonFreeAdd" -> stringResource(R.string.af_nonfreeadd)
    "UpstreamNonFree" -> stringResource(R.string.af_upstreamnonfree)
    "KnownVuln" -> stringResource(R.string.af_knownvuln)
    "NSFW" -> stringResource(R.string.af_nsfw)
    else -> code
}

/** Couleur pastel stable pour une clé (catégorie, identifiant). */
fun tintFor(key: String, tints: List<Color>): Color = tints[(key.hashCode() and 0x7fffffff) % tints.size]
