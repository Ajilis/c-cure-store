package io.github.ajilis.ccurestore.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.StoreApplication
import io.github.ajilis.ccurestore.ui.screens.AppDetailScreen
import io.github.ajilis.ccurestore.ui.screens.CatalogScreen

@Composable
fun StoreApp(viewModel: StoreViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val container = (context.applicationContext as StoreApplication).container
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val items = remember(state.catalog, state.installed, state.tasks) { state.items() }

    LaunchedEffect(state.message?.id) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message.text)
        viewModel.messageShown()
    }

    BackHandler(enabled = selectedId != null) { selectedId = null }

    if (state.needsInstallPermission) {
        AlertDialog(
            onDismissRequest = viewModel::dismissInstallPermission,
            title = { Text(stringResource(R.string.permission_title)) },
            text = { Text(stringResource(R.string.permission_text)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissInstallPermission()
                    context.startActivity(container.installer.unknownSourcesSettingsIntent())
                }) { Text(stringResource(R.string.permission_open_settings)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissInstallPermission) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    AnimatedContent(
        targetState = selectedId,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "screen",
    ) { id ->
        if (id == null) {
            CatalogScreen(
                state = state,
                items = items,
                listState = listState,
                snackbarHostState = snackbarHostState,
                onQueryChange = viewModel::setQuery,
                onFilterChange = viewModel::setFilter,
                onCategoryChange = viewModel::setCategory,
                onRefresh = viewModel::refresh,
                onOpen = { selectedId = it },
            )
        } else {
            AppDetailScreen(
                item = items.firstOrNull { it.app.id == id },
                snackbarHostState = snackbarHostState,
                onBack = { selectedId = null },
                onInstall = viewModel::install,
                onCancel = viewModel::cancel,
                onOpenApp = { pkg ->
                    container.installedApps.launchIntent(pkg)?.let { intent ->
                        runCatching { context.startActivity(intent) }
                    }
                },
                onUninstall = { pkg ->
                    try {
                        context.startActivity(Intent(Intent.ACTION_DELETE, "package:$pkg".toUri()))
                    } catch (e: ActivityNotFoundException) {
                        // Aucun écran de désinstallation disponible : rien à faire.
                    }
                },
            )
        }
    }
}
