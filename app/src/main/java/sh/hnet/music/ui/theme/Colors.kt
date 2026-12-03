package sh.hnet.music.ui.theme

import androidx.compose.ui.graphics.Color

// The app's default colors, all in one place. Settings › Appearance overrides the accents; these are what it
// starts with and what "Reset" goes back to.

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
