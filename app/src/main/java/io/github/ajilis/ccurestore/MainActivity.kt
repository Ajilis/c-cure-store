package io.github.ajilis.ccurestore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.ajilis.ccurestore.install.InstallEvent
import io.github.ajilis.ccurestore.install.InstallEvents
import io.github.ajilis.ccurestore.ui.StoreApp
import io.github.ajilis.ccurestore.ui.StoreViewModel
import io.github.ajilis.ccurestore.ui.theme.StoreTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: StoreViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Les confirmations d'installation demandées par le système ne sont lancées
        // que lorsque le store est au premier plan (Android bloque sinon l'ouverture d'activités).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                InstallEvents.confirmations.collect { pending ->
                    val next = pending.firstOrNull() ?: return@collect
                    InstallEvents.consumeConfirmation(next.packageName)
                    try {
                        startActivity(next.intent)
                    } catch (e: Exception) {
                        InstallEvents.emit(
                            InstallEvent.Failure(next.packageName, getString(R.string.install_failed))
                        )
                    }
                }
            }
        }

        setContent {
            StoreTheme {
                StoreApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // L'utilisateur a pu installer ou désinstaller une app ailleurs entre-temps.
        viewModel.refreshInstalled()
    }
}
