package sh.hnet.music.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The one accent color of the app (light orange): the file-format chip on the player page and the
 * equalizer's response curve. Change this single value to give the app another accent.
 */
val AccentColor = Color(0xFFFFB366)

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
    tertiary = Color(0xFFD0D0D0),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF2B2B2B),
    onTertiaryContainer = Color(0xFFF2F2F2),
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

/** Always the black scheme, independent of the system's light/dark setting and wallpaper colors. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MusicTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = BlackColorScheme,
        shapes = SmallerShapes,
        motionScheme = MotionScheme.standard(),
        content = content,
    )
}
