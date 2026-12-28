package io.github.supertoq.music.android.ui.components

import androidx.compose.runtime.compositionLocalOf

/**
 * Whether now playing lies open over the content, which is then still there but out of sight: what moves on its own
 * (PlayingIndicator) stands still meanwhile, so nothing is drawn for nobody.
 */
val LocalCovered = compositionLocalOf { false }
