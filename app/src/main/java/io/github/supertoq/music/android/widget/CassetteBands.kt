package io.github.supertoq.music.android.widget

import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import io.github.supertoq.music.android.R

/**
 * The colours the Playlist widget's cassette label band comes in: the nine of Settings › Theming, in their order.
 * Each widget keeps its own (PlaylistWidgetStore); red when none was chosen, as the band was before there was a choice.
 */
object CassetteBands {
    class Band(val color: Int, @StringRes val name: Int)

    val all = listOf(
        Band(0xFFFFA243.toInt(), R.string.label_band_orange),
        Band(0xFFFFD54F.toInt(), R.string.label_band_amber),
        Band(0xFFF2E394.toInt(), R.string.label_band_light_yellow),
        Band(0xFFEF3350.toInt(), R.string.label_band_red),
        Band(0xFFEF5350.toInt(), R.string.label_band_coral),
        Band(0xFF4DB6AC.toInt(), R.string.label_band_teal),
        Band(0xFF4DD0E1.toInt(), R.string.label_band_turquoise),
        Band(0xFF64B5F6.toInt(), R.string.label_band_blue),
        Band(0xFFE0E0E0.toInt(), R.string.label_band_light_gray),
    )

    val DEFAULT = 0xFFEF3350.toInt()

    /** [color] as offered, or the default for one that isn't (any more). */
    fun of(color: Int): Band = all.firstOrNull { it.color == color } ?: all.first { it.color == DEFAULT }

    /** Whether white print reads on [color]; else dark print. The reds keep their white 60. */
    fun light(color: Int): Boolean = ColorUtils.calculateLuminance(color) >= DARK_BELOW

    private const val DARK_BELOW = 0.3
}
