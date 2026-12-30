package io.github.supertoq.music.android.playback

/**
 * Unmuting with a soft fade-in: the mute key belongs to the screen, the fade to the service's player. While the service
 * runs, it puts its fade ([SoftPausePlayer.unmute]) here. Main thread only.
 */
object SoftUnmute {
    var fade: ((unmute: () -> Unit) -> Unit)? = null

    /** Runs [unmute], faded in when something plays; at once otherwise. */
    operator fun invoke(unmute: () -> Unit) {
        fade?.invoke(unmute) ?: unmute()
    }
}
