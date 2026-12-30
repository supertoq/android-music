package io.github.supertoq.music.android.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

/** Fixed colours: black surfaces, white and light grey text and icons; the system colours are not used. */
private val BlackColorScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF2B2B2B),
    onPrimaryContainer = Color(0xFFF2F2F2),
    inversePrimary = Color(0xFF5A5A5A),
    secondary = Color(0xFFC8C8C8),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF2B2B2B),
    onSecondaryContainer = Color(0xFFF2F2F2),
    tertiary = SecondAccentDefault,
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF404040),
    onTertiaryContainer = SecondAccentDefault,
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF1C1C1C),
    onSurfaceVariant = Color(0xFFB5B5B5),
    surfaceTint = Color(0xFF000000),
    inverseSurface = Color(0xFFE6E6E6),
    inverseOnSurface = Color(0xFF1A1A1A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF7A7A7A),
    outlineVariant = Color(0xFF303030),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2C2C2C),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0B0B0B),
    surfaceContainer = Color(0xFF141414),
    surfaceContainerHigh = Color(0xFF1C1C1C),
    surfaceContainerHighest = Color(0xFF262626),
)

/**
 * Smaller corners than Material's (about half): menus, list rows, dialogs, snackbars and cards take theirs from here.
 * Round buttons and the like keep their own shape.
 */
private val SmallerShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    largeIncreased = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp),
    extraLargeIncreased = RoundedCornerShape(16.dp),
    extraExtraLarge = RoundedCornerShape(24.dp),
)

/** A light grey scheme, the counterpart of [BlackColorScheme]: the same roles, dark text and icons on very light surfaces. */
private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF111111),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3E3E3),
    onPrimaryContainer = Color(0xFF1A1A1A),
    inversePrimary = Color(0xFFB0B0B0),
    secondary = Color(0xFF4A4A4A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E3E3),
    onSecondaryContainer = Color(0xFF1A1A1A),
    tertiary = Color(0xFF4A4A4A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE3E3E3),
    onTertiaryContainer = Color(0xFF1A1A1A),
    background = Color(0xFFF7F7F7),
    onBackground = Color(0xFF1A1A1A),
    surface = Color(0xFFF7F7F7),
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFE6E6E6),
    onSurfaceVariant = Color(0xFF4A4A4A),
    surfaceTint = Color(0xFFF7F7F7),
    inverseSurface = Color(0xFF303030),
    inverseOnSurface = Color(0xFFF2F2F2),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFF7A7A7A),
    outlineVariant = Color(0xFFCFCFCF),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDADADA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F2F2),
    surfaceContainer = Color(0xFFECECEC),
    surfaceContainerHigh = Color(0xFFE6E6E6),
    surfaceContainerHighest = Color(0xFFE0E0E0),
)

/** The base of the app: black or light grey. */
enum class AppBase { DARK, LIGHT }

/** What Settings > Theming sets: the base, the two accents (as stored, before any adjustment for the base) and the system bars' tint. */
data class AppearanceSettings(
    val base: AppBase = AppBase.DARK,
    val accent1: Color = AccentColor,
    /** Null until chosen: then [SecondAccentDefault], white (drawn as black on the light base). */
    val accent2: Color? = null,
    /** Whether the status bar and the navigation bar take on the tone of the app's bars beside them; off, they keep the background colour. */
    val tintSystemBars: Boolean = true,
)

/** The first accent as the app's own surfaces draw it (bars, curve, loading indicators): on the light base darker (see firstAccentOn). */
val LocalAccent = compositionLocalOf { AccentColor }

/** The first accent for text over the cover, which is always dark: the chosen colour on either base, where [LocalAccent] is darker on the light one. */
val LocalAccentOnCover = compositionLocalOf { AccentColor }

/**
 * The contrast the first accent keeps against the light base's rows: enough for bars, curves and icons, and readable
 * as text, if below text's 4.5 : 1 (to keep the orange an orange).
 */
private const val FIRST_ACCENT_CONTRAST = 3.0

/**
 * The first accent as [base] draws it on the app's own surfaces. On the light base a colour too light for it (the
 * orange among them) is darkened until it has [FIRST_ACCENT_CONTRAST] against the rows: the same hue, less lightness.
 * What is stored stays the chosen colour, and the swatches, the codec label over the cover and the widgets show it.
 */
fun firstAccentOn(base: AppBase, color: Color): Color =
    if (base != AppBase.LIGHT) color
    else Color(Contrast.darkened(color.toArgb(), LightColorScheme.surfaceContainer.toArgb(), FIRST_ACCENT_CONTRAST))

/**
 * The second accent as [base] draws it: on the light base each of its colours darker ([SecondAccent.onLight]), white as
 * black. What is stored stays the chosen colour, so on the black base it is as chosen again. A colour saved by an
 * earlier version that is no longer on offer is drawn as it is on both bases.
 */
fun secondAccentOn(base: AppBase, color: Color): Color {
    if (base != AppBase.LIGHT) return color
    val argb = color.toArgb()
    return SecondAccents.firstOrNull { it.color.toArgb() == argb }?.onLight ?: color
}

private fun schemeFor(settings: AppearanceSettings): ColorScheme {
    val light = settings.base == AppBase.LIGHT
    val chosen = settings.accent2 ?: SecondAccentDefault
    val second = secondAccentOn(settings.base, chosen)
    // The second accent's round icon backgrounds: a faint tint of it on the base
    val container = if (light) lerp(Color.White, second, 0.18f) else lerp(Color.Black, second, 0.25f)
    return (if (light) LightColorScheme else BlackColorScheme).copy(
        tertiary = second,
        onTertiary = if (second.luminance() > 0.4f) Color.Black else Color.White,
        tertiaryContainer = container,
        onTertiaryContainer = second,
    )
}

/** The base and accents from Settings > Theming (black, orange and white by default; on the light base both accents darker, white as black), independent of the system's colours. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MusicTheme(settings: AppearanceSettings = AppearanceSettings(), content: @Composable () -> Unit) {
    val accent = remember(settings.base, settings.accent1) { firstAccentOn(settings.base, settings.accent1) }
    CompositionLocalProvider(LocalAccent provides accent, LocalAccentOnCover provides settings.accent1) {
        MaterialExpressiveTheme(
            colorScheme = schemeFor(settings),
            shapes = SmallerShapes,
            motionScheme = MotionScheme.standard(),
            content = content,
        )
    }
}
