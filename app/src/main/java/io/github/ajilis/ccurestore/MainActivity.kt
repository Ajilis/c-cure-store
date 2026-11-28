package io.github.ajilis.ccurestore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.ajilis.ccurestore.install.InstallEvent
import io.github.ajilis.ccurestore.install.InstallEvents
import io.github.ajilis.ccurestore.ui.SplashOverlay
import io.github.ajilis.ccurestore.ui.StoreApp
import io.github.ajilis.ccurestore.ui.StoreViewModel
import io.github.ajilis.ccurestore.ui.theme.StoreTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {

    private val viewModel: StoreViewModel by viewModels()

    /** Passe à vrai quand l'écran système (logo) a fini de disparaître. */
    private var systemSplashGone by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Écran de démarrage système : logo C-Cure sur fond sombre (thème Theme.CCureStore.Starting),
        // puis fondu vers l'écran illustré déjà dessiné en dessous.
        installSplashScreen().setOnExitAnimationListener { provider ->
            provider.view.animate()
                .alpha(0f)
                .setDuration(300L)
                .withEndAction {
                    provider.remove()
                    systemSplashGone = true
                }
                .start()
        }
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
                // Écran illustré : affiché au démarrage à froid seulement (pas après une rotation),
                // au moins 1,5 s et au plus 4 s, le temps que le catalogue soit prêt.
                var showSplash by rememberSaveable { mutableStateOf(savedInstanceState == null) }
                LaunchedEffect(Unit) {
                    if (!showSplash) return@LaunchedEffect
                    // La durée minimale ne compte qu'une fois le logo système parti
                    // (au plus 3 s d'attente, au cas où Android n'afficherait pas d'écran système).
                    withTimeoutOrNull(3_000) { snapshotFlow { systemSplashGone }.first { it } }
                    delay(1_500)
                    withTimeoutOrNull(2_500) { viewModel.state.first { !it.isLoading } }
                    showSplash = false
                }
                // Icônes de la barre d'état claires sur l'image sombre, puis selon le thème.
                val darkTheme = isSystemInDarkTheme()
                LaunchedEffect(showSplash, darkTheme) {
                    WindowCompat.getInsetsController(window, window.decorView)
                        .isAppearanceLightStatusBars = !showSplash && !darkTheme
                }
                Box(Modifier.fillMaxSize()) {
                    StoreApp(viewModel)
                    AnimatedVisibility(
                        visible = showSplash,
                        enter = EnterTransition.None,
                        exit = fadeOut(tween(durationMillis = 450)),
                    ) {
                        SplashOverlay()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // L'utilisateur a pu installer ou désinstaller une app ailleurs entre-temps.
        viewModel.refreshInstalled()
    }
}
