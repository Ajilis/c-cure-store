package io.github.ajilis.ccurestore.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.StoreApplication
import io.github.ajilis.ccurestore.data.AppStatus
import io.github.ajilis.ccurestore.ui.components.AppActions
import io.github.ajilis.ccurestore.ui.components.StoreTab
import io.github.ajilis.ccurestore.ui.components.TabBar
import io.github.ajilis.ccurestore.ui.screens.AppDetailScreen
import io.github.ajilis.ccurestore.ui.screens.ConfigGuideDialog
import io.github.ajilis.ccurestore.ui.screens.AppsScreen
import io.github.ajilis.ccurestore.ui.screens.SearchScreen
import io.github.ajilis.ccurestore.ui.screens.TodayScreen
import io.github.ajilis.ccurestore.ui.screens.UpdatesScreen
import io.github.ajilis.ccurestore.ui.theme.Store

@Composable
fun StoreApp(viewModel: StoreViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val container = (context.applicationContext as StoreApplication).container
    val snackbarHostState = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(StoreTab.TODAY) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val items = remember(state.catalog, state.installed, state.tasks, state.configTasks) { state.items() }
    val updateCount = items.count { it.status == AppStatus.UPDATE_AVAILABLE }
    val listStates = StoreTab.entries.associateWith { rememberLazyListState() }

    val actions = remember(viewModel, context) {
        AppActions(
            show = { selectedId = it },
            install = viewModel::install,
            cancel = viewModel::cancel,
            open = { pkg ->
                container.installedApps.launchIntent(pkg)?.let { intent -> runCatching { context.startActivity(intent) } }
            },
            uninstall = { pkg ->
                try {
                    context.startActivity(Intent(Intent.ACTION_DELETE, "package:$pkg".toUri()))
                } catch (e: ActivityNotFoundException) {
                    // Aucun écran de désinstallation disponible : rien à faire.
                }
            },
            openUrl = { url -> runCatching { uriHandler.openUri(url) } },
            installConfig = viewModel::installConfig,
            showConfigGuide = viewModel::showConfigGuide,
            applyWallpaper = viewModel::applyWallpaper,
            saveWallpaper = viewModel::saveWallpaper,
        )
    }

    // Android 8–9 : le fichier de configuration est enregistré là où l'utilisateur le choisit.
    val saveConfigLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri -> viewModel.saveConfigTo(uri) }
    LaunchedEffect(state.configSaveRequest) {
        val fileName = state.configSaveRequest ?: return@LaunchedEffect
        viewModel.configSaveRequestLaunched()
        runCatching { saveConfigLauncher.launch(fileName) }.onFailure { viewModel.saveConfigTo(null) }
    }

    state.configGuide?.let { appId ->
        val item = items.firstOrNull { it.app.id == appId }
        if (item?.app?.config != null) {
            ConfigGuideDialog(item, onOpen = { actions.open(appId) }, onDismiss = viewModel::dismissConfigGuide)
        } else {
            LaunchedEffect(appId) { viewModel.dismissConfigGuide() }
        }
    }

    LaunchedEffect(state.message?.id) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message.text)
        viewModel.messageShown()
    }

    BackHandler(enabled = selectedId != null || tab != StoreTab.TODAY) {
        if (selectedId != null) selectedId = null else tab = StoreTab.TODAY
    }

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

    Scaffold(
        containerColor = Store.colors.background,
        bottomBar = {
            TabBar(selected = tab, updates = updateCount) { selectedTab ->
                selectedId = null
                tab = selectedTab
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = selectedId to tab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screen",
            ) { (id, currentTab) ->
                if (id != null) {
                    AppDetailScreen(
                        item = items.firstOrNull { it.app.id == id },
                        backLabel = stringResource(currentTab.label),
                        actions = actions,
                        contentPadding = padding,
                        onBack = { selectedId = null },
                    )
                } else {
                    val listState = listStates.getValue(currentTab)
                    when (currentTab) {
                        StoreTab.TODAY -> TodayScreen(state, items, actions, listState, padding, viewModel::refresh)
                        StoreTab.APPS -> AppsScreen(state, items, actions, listState, padding, viewModel::refresh)
                        StoreTab.UPDATES -> UpdatesScreen(state, items, actions, listState, padding, viewModel::refresh)
                        StoreTab.SEARCH -> SearchScreen(
                            state, items, actions, listState, padding,
                            onQueryChange = viewModel::setQuery,
                            onCategoryChange = viewModel::setCategory,
                        )
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(Store.colors.background.copy(alpha = 0.96f)),
            )
        }
    }
}
