package io.github.ajilis.ccurestore.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Palette inspirée des stores mobiles « à la iOS » : fonds neutres, un seul accent bleu,
 * textes secondaires gris, séparateurs fins. Couleurs fixes (pas de couleurs dynamiques).
 */
@Immutable
data class StorePalette(
    val accent: Color,
    val background: Color,
    val groupedBackground: Color,
    val card: Color,
    val label: Color,
    val secondaryLabel: Color,
    val separator: Color,
    val fill: Color,
    val tabBar: Color,
    val badge: Color,
    val warning: Color,
    val cardTints: List<Color>,
)

private val Light = StorePalette(
    accent = Color(0xFF007AFF),
    background = Color(0xFFFFFFFF),
    groupedBackground = Color(0xFFF2F2F7),
    card = Color(0xFFFFFFFF),
    label = Color(0xFF000000),
    secondaryLabel = Color(0xFF8A8A8E),
    separator = Color(0xFFD1D1D6),
    fill = Color(0xFFEEEEF0),
    tabBar = Color(0xFFF9F9F9),
    badge = Color(0xFFFF3B30),
    warning = Color(0xFFFF9500),
    cardTints = listOf(
        Color(0xFFDCEBFF), Color(0xFFE3F7E8), Color(0xFFFFEBD9),
        Color(0xFFF1E4FF), Color(0xFFFFE3EC), Color(0xFFDDF5F7),
    ),
)

private val Dark = StorePalette(
    accent = Color(0xFF0A84FF),
    background = Color(0xFF000000),
    groupedBackground = Color(0xFF000000),
    card = Color(0xFF1C1C1E),
    label = Color(0xFFFFFFFF),
    secondaryLabel = Color(0xFF8D8D93),
    separator = Color(0xFF38383A),
    fill = Color(0xFF2C2C2E),
    tabBar = Color(0xFF161616),
    badge = Color(0xFFFF453A),
    warning = Color(0xFFFF9F0A),
    cardTints = listOf(
        Color(0xFF14284A), Color(0xFF15361F), Color(0xFF402A14),
        Color(0xFF2E1E47), Color(0xFF451C2B), Color(0xFF123A3E),
    ),
)

val LocalStorePalette = staticCompositionLocalOf { Light }

/** Raccourci : `Store.colors.accent`. */
object Store {
    val colors: StorePalette
        @Composable get() = LocalStorePalette.current
}

private val StoreTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
)

@Composable
fun StoreTheme(content: @Composable () -> Unit) {
    val palette = if (isSystemInDarkTheme()) Dark else Light
    val dark = palette === Dark
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = palette.accent,
        onPrimary = Color.White,
        background = palette.background,
        onBackground = palette.label,
        surface = palette.background,
        onSurface = palette.label,
        surfaceVariant = palette.fill,
        onSurfaceVariant = palette.secondaryLabel,
        surfaceContainer = palette.card,
        surfaceContainerHigh = palette.card,
        surfaceContainerHighest = palette.fill,
        outline = palette.separator,
        outlineVariant = palette.separator,
        error = palette.badge,
    )
    CompositionLocalProvider(LocalStorePalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = StoreTypography, content = content)
    }
}
