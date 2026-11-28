package io.github.ajilis.ccurestore.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.data.AppStatus
import io.github.ajilis.ccurestore.ui.AppItem
import io.github.ajilis.ccurestore.ui.Task
import kotlin.math.roundToInt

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
        modifier = modifier.size(size).clip(RoundedCornerShape(size / 4)),
    )
}

/** Libellé court de l'état d'une application (liste). */
@Composable
fun StatusText(item: AppItem) {
    val (text, color) = when (val task = item.task) {
        is Task.Downloading -> (task.progress?.let { "${(it * 100).roundToInt()} %" }
            ?: stringResource(R.string.status_downloading)) to MaterialTheme.colorScheme.primary
        Task.Installing -> stringResource(R.string.status_installing) to MaterialTheme.colorScheme.primary
        Task.AwaitingUser -> stringResource(R.string.status_awaiting_user) to MaterialTheme.colorScheme.primary
        null -> when (item.status) {
            AppStatus.UPDATE_AVAILABLE -> stringResource(R.string.status_update) to MaterialTheme.colorScheme.primary
            AppStatus.UP_TO_DATE, AppStatus.INSTALLED ->
                stringResource(R.string.status_installed) to MaterialTheme.colorScheme.onSurfaceVariant
            AppStatus.NOT_INSTALLED -> "" to Color.Unspecified
        }
    }
    if (text.isNotEmpty()) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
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
