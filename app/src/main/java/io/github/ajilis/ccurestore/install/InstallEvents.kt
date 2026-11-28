package io.github.ajilis.ccurestore.install

import android.content.Intent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface InstallEvent {
    val packageName: String

    data class Success(override val packageName: String) : InstallEvent
    data class Cancelled(override val packageName: String) : InstallEvent
    data class AwaitingUser(override val packageName: String) : InstallEvent
    data class Failure(override val packageName: String, val message: String) : InstallEvent
}

/** Confirmation système en attente : l'activité la lance dès qu'elle est au premier plan. */
data class PendingConfirmation(val packageName: String, val intent: Intent)

/** Pont entre le BroadcastReceiver (résultats PackageInstaller) et l'interface. */
object InstallEvents {
    private val _events = MutableSharedFlow<InstallEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<InstallEvent> = _events.asSharedFlow()

    private val _confirmations = MutableStateFlow<List<PendingConfirmation>>(emptyList())
    val confirmations: StateFlow<List<PendingConfirmation>> = _confirmations.asStateFlow()

    fun emit(event: InstallEvent) {
        _events.tryEmit(event)
    }

    fun requestConfirmation(packageName: String, intent: Intent) {
        _confirmations.update { list ->
            list.filterNot { it.packageName == packageName } + PendingConfirmation(packageName, intent)
        }
        emit(InstallEvent.AwaitingUser(packageName))
    }

    fun consumeConfirmation(packageName: String) {
        _confirmations.update { list -> list.filterNot { it.packageName == packageName } }
    }
}
