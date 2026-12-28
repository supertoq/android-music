package io.github.supertoq.music.android.ui.theme

import androidx.compose.ui.graphics.Color

// The app's default colours, all in one place. Settings > Theming overrides the accents; these are what it
// starts with and what "Reset" goes back to.

/**
 * The one accent colour of the app (light orange): the file-format chip on the player page and the
 * equaliser's response curve. Change this single value to give the app another accent.
 */
val AccentColor = Color(0xffffa243)

/** The second accent until one is chosen: white, which the light base draws as black (see secondAccentOn). */
val SecondAccentDefault = Color(0xFFFFFFFF)

/**
 * One of the second accent's colours: [color] as chosen and as the black base draws it, [onLight] as the light base
 * draws it (darker, so it stands out from the light grey; white as black).
 */
data class SecondAccent(val color: Color, val onLight: Color)

/**
 * The colours on offer for the second accent, in two rows of five: muted tones that sit quietly beside the orange
 * first accent. The second accent marks what the signal path changes (ReplayGain, volume, an active equaliser on the
 * Output page) and the equaliser curve being edited.
 */
val SecondAccents = listOf(
    SecondAccent(SecondAccentDefault, Color(0xFF000000)), // White
    SecondAccent(Color(0xFFE3CFAE), Color(0xFF94764A)), // Champagne
    SecondAccent(Color(0xFFA9C4A4), Color(0xFF5A7A55)), // Sage
    SecondAccent(Color(0xFFA3B8CC), Color(0xFF4D6782)), // Steel blue
    SecondAccent(Color(0xFFB9B2DA), Color(0xFF675F96)), // Lavender
    SecondAccent(Color(0xFFD8A7A3), Color(0xFF9C5F59)), // Dusty rose
    SecondAccent(Color(0xFFC8706A), Color(0xFF94403A)), // Garnet
    SecondAccent(Color(0xFF8FB5B3), Color(0xFF3F6D6A)), // Petrol
    SecondAccent(Color(0xFFBCC2C8), Color(0xFF5E666E)), // Pewter
    SecondAccent(Color(0xFFC9A7C2), Color(0xFF7D5675)), // Mauve
)

/** Text and icons on [AccentColor] when it is used as a filled surface. */
val OnAccentColor = Color(0xFF000000)
