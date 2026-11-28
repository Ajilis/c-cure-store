package io.github.ajilis.ccurestore.ui

import android.app.Application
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
import io.github.ajilis.ccurestore.data.InstalledApp
import io.github.ajilis.ccurestore.data.UnsupportedCatalogException
import io.github.ajilis.ccurestore.data.statusOf
import io.github.ajilis.ccurestore.install.ApkVerificationException
import io.github.ajilis.ccurestore.install.InstallEvent
import io.github.ajilis.ccurestore.install.InstallEvents
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Tâche en cours sur une application. */
sealed interface Task {
    /** progress dans [0, 1], ou null tant que la taille est inconnue. */
    data class Downloading(val progress: Float?) : Task
    data object Installing : Task
    data object AwaitingUser : Task
}

enum class AppFilter { ALL, INSTALLED, UPDATES }

data class AppItem(
    val app: CatalogApp,
    val asset: CatalogAsset?,
    val installed: InstalledApp?,
    val status: AppStatus,
    val task: Task?,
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
) {
    val categories: List<String>
        get() = catalog?.apps.orEmpty().flatMap { it.categories }.distinct().sorted()

    fun items(deviceAbis: List<String> = Build.SUPPORTED_ABIS.toList(), sdkInt: Int = Build.VERSION.SDK_INT): List<AppItem> =
        catalog?.apps.orEmpty().map { app ->
            val asset = app.release?.assets?.let { AssetSelector.select(it, deviceAbis, sdkInt) }
            val installedApp = installed[app.id]
            AppItem(app, asset, installedApp, statusOf(app, asset, installedApp), tasks[app.id])
        }
}

class StoreViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as StoreApplication).container
    private val _state = MutableStateFlow(StoreUiState())
    val state: StateFlow<StoreUiState> = _state.asStateFlow()

    private val jobs = mutableMapOf<String, Job>()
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
