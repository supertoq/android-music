package io.github.supertoq.music.android.ui.player

/**
 * Where the player page shows the file's format (codec, bit depth, rate): nowhere, over the cover, between cover and
 * title, or above the seek bar between the queue and volume buttons (Off and the last, owner's request 23.12.2026).
 */
enum class FormatLabelPosition { OFF, COVER, ABOVE_TITLE, ABOVE_SEEK_BAR }
