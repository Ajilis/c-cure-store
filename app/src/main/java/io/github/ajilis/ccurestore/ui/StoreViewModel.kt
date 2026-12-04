package io.github.ajilis.ccurestore.ui

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.ajilis.ccurestore.R
import io.github.ajilis.ccurestore.StoreApplication
import io.github.ajilis.ccurestore.data.AppStatus
import io.github.ajilis.ccurestore.data.AssetSelector
import io.github.ajilis.ccurestore.data.Catalog
import io.github.ajilis.ccurestore.data.CatalogApp
import io.github.ajilis.ccurestore.data.CatalogAsset
import io.github.ajilis.ccurestore.data.CatalogWallpaper
import io.github.ajilis.ccurestore.data.InstalledApp
import io.github.ajilis.ccurestore.data.UnsupportedCatalogException
import io.github.ajilis.ccurestore.data.statusOf
import io.github.ajilis.ccurestore.install.ApkVerificationException
import io.github.ajilis.ccurestore.install.CatalogFiles
import io.github.ajilis.ccurestore.install.FileIntegrityException
import io.github.ajilis.ccurestore.install.InstallEvent
import io.github.ajilis.ccurestore.install.InstallEvents
import io.github.ajilis.ccurestore.install.WallpaperNotAllowedException
import io.github.ajilis.ccurestore.install.WallpaperTarget
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tâche en cours sur une application. */
sealed interface Task {
    /** progress dans [0, 1], ou null tant que la taille est inconnue. */
    data class Downloading(val progress: Float?) : Task
    data object Installing : Task
    data object AwaitingUser : Task
}

/** Fichier de configuration d'une application (voir CatalogConfig). */
sealed interface ConfigTask {
    data object Downloading : ConfigTask
    /** inDownloads : enregistré dans Téléchargements (Android 10+) ou à l'emplacement choisi. */
    data class Saved(val fileName: String, val inDownloads: Boolean) : ConfigTask
}

/** Fond d'écran en cours de téléchargement pour être appliqué ou enregistré. */
enum class WallpaperTask { APPLYING, SAVING }

enum class AppFilter { ALL, INSTALLED, UPDATES }

data class AppItem(
    val app: CatalogApp,
    val asset: CatalogAsset?,
    val installed: InstalledApp?,
    val status: AppStatus,
    val task: Task?,
    val configTask: ConfigTask? = null,
)

data class UiMessage(val text: String, val id: Long = System.nanoTime())

data class StoreUiState(
    val catalog: Catalog? = null,
    val installed: Map<String, InstalledApp> = emptyMap(),
    val tasks: Map<String, Task> = emptyMap(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val query: String = "",
    val filter: AppFilter = AppFilter.ALL,
    val category: String? = null,
    val message: UiMessage? = null,
    val needsInstallPermission: Boolean = false,
    val configTasks: Map<String, ConfigTask> = emptyMap(),
    /** Application dont le guide d'import de configuration est affiché. */
    val configGuide: String? = null,
    /** Android 8–9 : nom de fichier à proposer dans le sélecteur « Enregistrer sous ». */
    val configSaveRequest: String? = null,
    val wallpaperTasks: Map<String, WallpaperTask> = emptyMap(),
) {
    val categories: List<String>
        get() = catalog?.apps.orEmpty().flatMap { it.categories }.distinct().sorted()

    fun items(deviceAbis: List<String> = Build.SUPPORTED_ABIS.toList(), sdkInt: Int = Build.VERSION.SDK_INT): List<AppItem> =
        catalog?.apps.orEmpty().map { app ->
            val asset = app.release?.assets?.let { AssetSelector.select(it, deviceAbis, sdkInt) }
            val installedApp = installed[app.id]
            AppItem(app, asset, installedApp, statusOf(app, asset, installedApp), tasks[app.id], configTasks[app.id])
        }
}

class StoreViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as StoreApplication).container
    private val _state = MutableStateFlow(StoreUiState())
    val state: StateFlow<StoreUiState> = _state.asStateFlow()

    private val jobs = mutableMapOf<String, Job>()
    private var pendingConfig: PendingConfig? = null

    private class PendingConfig(val appId: String, val fileName: String, val bytes: ByteArray)

    /** Dernière image téléchargée : « Enregistrer » après « Appliquer » ne la retélécharge pas. */
    private var lastWallpaper: Pair<String, ByteArray>? = null
    private val downloadedFiles = mutableMapOf<String, File>()

    init {
        viewModelScope.launch {
            container.catalogRepository.loadCached()?.let { cached ->
                _state.update { it.copy(catalog = cached, isLoading = false) }
                refreshInstalled()
            }
            refresh()
        }
        viewModelScope.launch {
            InstallEvents.events.collect { onInstallEvent(it) }
        }
    }

    // ------------------------------------------------------------------ catalogue

    fun refresh() {
        if (_state.value.isRefreshing) return
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true) }
            try {
                val catalog = container.catalogRepository.fetch()
                _state.update { it.copy(catalog = catalog, error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UnsupportedCatalogException) {
                _state.update { it.copy(error = text(R.string.error_catalog_format)) }
            } catch (e: Exception) {
                val key = if (_state.value.catalog == null) R.string.error_catalog_offline_empty
                else R.string.error_catalog_offline_cached
                _state.update { it.copy(error = text(key)) }
            } finally {
                _state.update { it.copy(isRefreshing = false, isLoading = false) }
            }
            refreshInstalled()
        }
    }

    fun refreshInstalled() {
        val ids = _state.value.catalog?.apps?.map { it.id } ?: return
        viewModelScope.launch {
            val installed = container.installedApps.load(ids)
            _state.update { it.copy(installed = installed) }
        }
    }

    fun setQuery(query: String) = _state.update { it.copy(query = query) }
    fun setFilter(filter: AppFilter) = _state.update { it.copy(filter = filter) }
    fun setCategory(category: String?) = _state.update { it.copy(category = category) }
    fun messageShown() = _state.update { it.copy(message = null) }
    fun dismissInstallPermission() = _state.update { it.copy(needsInstallPermission = false) }

    // ------------------------------------------------------------------ installation

    fun install(item: AppItem) {
        val app = item.app
        val asset = item.asset
        if (_state.value.tasks.containsKey(app.id)) return
        if (asset == null) {
            showMessage(text(R.string.no_compatible_apk))
            return
        }
        if (!container.installer.canRequestInstalls()) {
            _state.update { it.copy(needsInstallPermission = true) }
            return
        }
        jobs[app.id] = viewModelScope.launch {
            setTask(app.id, Task.Downloading(null))
            try {
                val fileName = "${app.id}-${asset.versionCode ?: asset.name.hashCode()}.apk"
                val apk = container.downloader.download(asset, fileName) { progress ->
                    setTask(app.id, Task.Downloading(progress))
                }
                downloadedFiles[app.id] = apk
                setTask(app.id, Task.Installing)
                withContext(Dispatchers.IO) {
                    container.installer.verify(apk, app, asset, container.installedApps.get(app.id))
                }
                container.installer.install(apk, app.id)
                // La suite arrive via InstallEvents (succès, échec ou confirmation demandée).
            } catch (e: CancellationException) {
                finish(app.id)
                throw e
            } catch (e: ApkVerificationException) {
                finish(app.id)
                showMessage(verificationMessage(e))
            } catch (e: IOException) {
                finish(app.id)
                showMessage(text(R.string.download_failed, app.name))
            } catch (e: Exception) {
                finish(app.id)
                showMessage(text(R.string.install_failed_named, app.name, e.message ?: ""))
            }
        }
    }

    fun cancel(packageName: String) {
        jobs.remove(packageName)?.cancel()
        finish(packageName)
    }

    // ------------------------------------------------------------------ configuration

    fun installConfig(item: AppItem) {
        val app = item.app
        val config = app.config ?: return
        if (_state.value.configTasks[app.id] == ConfigTask.Downloading) return
        viewModelScope.launch {
            setConfigTask(app.id, ConfigTask.Downloading)
            val bytes = try {
                container.catalogFiles.download(config)
            } catch (e: CancellationException) {
                clearConfigTask(app.id)
                throw e
            } catch (e: FileIntegrityException) {
                clearConfigTask(app.id)
                showMessage(text(R.string.config_integrity_failed))
                return@launch
            } catch (e: Exception) {
                clearConfigTask(app.id)
                showMessage(text(R.string.config_download_failed, app.name))
                return@launch
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    container.catalogFiles.saveToDownloads(config.fileName, bytes)
                    configSaved(app.id, ConfigTask.Saved(config.fileName, inDownloads = true))
                } catch (e: CancellationException) {
                    clearConfigTask(app.id)
                    throw e
                } catch (e: Exception) {
                    clearConfigTask(app.id)
                    showMessage(text(R.string.config_save_failed))
                }
            } else {
                // Pas d'accès direct à Téléchargements avant Android 10 sans permission : on demande où enregistrer.
                pendingConfig = PendingConfig(app.id, config.fileName, bytes)
                _state.update { it.copy(configSaveRequest = config.fileName) }
            }
        }
    }

    /** Le sélecteur « Enregistrer sous » a été ouvert. */
    fun configSaveRequestLaunched() = _state.update { it.copy(configSaveRequest = null) }

    /** Résultat du sélecteur « Enregistrer sous » (null = annulé). */
    fun saveConfigTo(uri: Uri?) {
        val pending = pendingConfig ?: return
        pendingConfig = null
        _state.update { it.copy(configSaveRequest = null) }
        if (uri == null) {
            clearConfigTask(pending.appId)
            return
        }
        viewModelScope.launch {
            try {
                container.catalogFiles.saveTo(uri, pending.bytes)
                configSaved(pending.appId, ConfigTask.Saved(pending.fileName, inDownloads = false))
            } catch (e: CancellationException) {
                clearConfigTask(pending.appId)
                throw e
            } catch (e: Exception) {
                clearConfigTask(pending.appId)
                showMessage(text(R.string.config_save_failed))
            }
        }
    }

    // ------------------------------------------------------------------ fonds d'écran

    fun applyWallpaper(wallpaper: CatalogWallpaper, target: WallpaperTarget) =
        wallpaperJob(wallpaper, WallpaperTask.APPLYING) { bytes ->
            try {
                container.wallpapers.apply(bytes, target)
                showMessage(text(R.string.wallpaper_applied))
            } catch (e: WallpaperNotAllowedException) {
                showMessage(text(R.string.wallpaper_not_allowed))
            }
        }

    fun saveWallpaper(wallpaper: CatalogWallpaper) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        wallpaperJob(wallpaper, WallpaperTask.SAVING) { bytes ->
            container.catalogFiles.saveToPictures(wallpaper.fileName, bytes)
            showMessage(text(R.string.wallpaper_saved))
        }
    }

    private fun wallpaperJob(wallpaper: CatalogWallpaper, task: WallpaperTask, action: suspend (ByteArray) -> Unit) {
        if (_state.value.wallpaperTasks.containsKey(wallpaper.id)) return
        viewModelScope.launch {
            _state.update { it.copy(wallpaperTasks = it.wallpaperTasks + (wallpaper.id to task)) }
            try {
                val bytes = lastWallpaper?.takeIf { it.first == wallpaper.sha256 }?.second
                    ?: container.catalogFiles.download(wallpaper.path, wallpaper.sha256, CatalogFiles.MAX_WALLPAPER_BYTES)
                        .also { lastWallpaper = wallpaper.sha256 to it }
                action(bytes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FileIntegrityException) {
                showMessage(text(R.string.wallpaper_integrity_failed))
            } catch (e: IOException) {
                showMessage(text(R.string.wallpaper_download_failed))
            } catch (e: Exception) {
                showMessage(text(if (task == WallpaperTask.APPLYING) R.string.wallpaper_failed else R.string.wallpaper_save_failed))
            } finally {
                _state.update { it.copy(wallpaperTasks = it.wallpaperTasks - wallpaper.id) }
            }
        }
    }

    fun showConfigGuide(appId: String) = _state.update { it.copy(configGuide = appId) }
    fun dismissConfigGuide() = _state.update { it.copy(configGuide = null) }

    private fun configSaved(appId: String, saved: ConfigTask.Saved) =
        _state.update { it.copy(configTasks = it.configTasks + (appId to saved), configGuide = appId) }

    private fun setConfigTask(appId: String, task: ConfigTask) =
        _state.update { it.copy(configTasks = it.configTasks + (appId to task)) }

    private fun clearConfigTask(appId: String) =
        _state.update { it.copy(configTasks = it.configTasks - appId) }

    private fun onInstallEvent(event: InstallEvent) {
        val name = _state.value.catalog?.apps?.firstOrNull { it.id == event.packageName }?.name
            ?: event.packageName
        when (event) {
            is InstallEvent.AwaitingUser -> setTask(event.packageName, Task.AwaitingUser)
            is InstallEvent.Success -> {
                finish(event.packageName)
                showMessage(text(R.string.install_success, name))
                refreshInstalled()
            }
            is InstallEvent.Cancelled -> finish(event.packageName)
            is InstallEvent.Failure -> {
                finish(event.packageName)
                showMessage(text(R.string.install_failed_named, name, event.message))
            }
        }
    }

    private fun finish(packageName: String) {
        jobs.remove(packageName)
        container.downloader.delete(downloadedFiles.remove(packageName))
        _state.update { it.copy(tasks = it.tasks - packageName) }
    }

    private fun setTask(packageName: String, task: Task) =
        _state.update { it.copy(tasks = it.tasks + (packageName to task)) }

    private fun showMessage(text: String) = _state.update { it.copy(message = UiMessage(text)) }

    private fun verificationMessage(e: ApkVerificationException): String = when (e.reason) {
        ApkVerificationException.Reason.HASH_MISMATCH -> text(R.string.verify_hash_mismatch)
        ApkVerificationException.Reason.UNREADABLE -> text(R.string.verify_unreadable)
        ApkVerificationException.Reason.WRONG_PACKAGE -> text(R.string.verify_wrong_package, e.message ?: "")
        ApkVerificationException.Reason.UNEXPECTED_SIGNER -> text(R.string.verify_unexpected_signer)
        ApkVerificationException.Reason.SIGNER_CHANGED -> text(R.string.verify_signer_changed)
    }

    private fun text(@StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)
}
