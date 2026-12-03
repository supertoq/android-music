package sh.hnet.music.ui.theme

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * The one accent color of the app (light orange): the file-format chip on the player page and the
 * equalizer's response curve. Change this single value to give the app another accent.
 */
val AccentColor = Color(0xffffa243)

/**
 * The second, quieter accent on the black base (a soft yellow): what the signal path changes (ReplayGain, volume, an
 * active equalizer on the Output page) and the equalizer curve being edited. Change this value to recolor both.
 */
val SecondAccentColor = Color(0xFFF2E394)

/** The second accent on the light base, until one is chosen: the pink of the original app. */
val SecondAccentColorLight = Color(0xFFD6538F)

/** Text and icons on [AccentColor] when it is used as a filled surface. */
val OnAccentColor = Color(0xFF000000)

/** Fixed colors: black surfaces, white and light gray text and icons; the system colors are not used. */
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
    tertiary = SecondAccentColor,
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF3A3722),
    onTertiaryContainer = SecondAccentColor,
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

/** A light gray scheme, the counterpart of [BlackColorScheme]: the same roles, dark text and icons on very light surfaces. */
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

/** The base of the app: black or light gray. */
enum class AppBase { DARK, LIGHT }

/** What Settings › Appearance sets: the base and the two accents (as stored, before any adjustment for the base). */
data class AppearanceSettings(
    val base: AppBase = AppBase.DARK,
    val accent1: Color = AccentColor,
    /** Null until chosen: then the base's own default (yellow on black, pink on light). */
    val accent2: Color? = null,
)

/** The first accent as the app's own surfaces draw it: on the light base darkened until it can be read there. */
val LocalAccent = compositionLocalOf { AccentColor }

/** The first accent as chosen: for text over the cover, which is always dark. */
val LocalAccentOnCover = compositionLocalOf { AccentColor }

private const val LIGHT_BASE_SURFACE = 0xFFF7F7F7

/** Darkens [color] in steps until its contrast against the light surface reaches 3:1 (large text and graphics). */
private fun readableOnLight(color: Color): Color {
    val surface = Color(LIGHT_BASE_SURFACE)
    var c = color
    repeat(20) {
        val contrast = (surface.luminance() + 0.05f) / (c.luminance() + 0.05f)
        if (contrast >= 3f) return c
        c = Color(c.red * 0.9f, c.green * 0.9f, c.blue * 0.9f, c.alpha)
    }
    return c
}

private fun schemeFor(settings: AppearanceSettings): ColorScheme {
    val light = settings.base == AppBase.LIGHT
    val chosen = settings.accent2 ?: if (light) SecondAccentColorLight else SecondAccentColor
    val second = if (light) readableOnLight(chosen) else chosen
    // The second accent's round icon backgrounds: a faint tint of it on the base
    val container = if (light) lerp(Color.White, second, 0.18f) else lerp(Color.Black, second, 0.25f)
    return (if (light) LightColorScheme else BlackColorScheme).copy(
        tertiary = second,
        onTertiary = if (second.luminance() > 0.4f) Color.Black else Color.White,
        tertiaryContainer = container,
        onTertiaryContainer = second,
    )
}

/** The base and accents from Settings › Appearance (black, orange and yellow by default; pink instead of yellow on the light base), independent of the system's colors. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MusicTheme(settings: AppearanceSettings = AppearanceSettings(), content: @Composable () -> Unit) {
    val accent = if (settings.base == AppBase.LIGHT) readableOnLight(settings.accent1) else settings.accent1
    CompositionLocalProvider(LocalAccent provides accent, LocalAccentOnCover provides settings.accent1) {
        MaterialExpressiveTheme(
            colorScheme = schemeFor(settings),
            shapes = SmallerShapes,
            motionScheme = MotionScheme.standard(),
            content = content,
        )
    }
}
