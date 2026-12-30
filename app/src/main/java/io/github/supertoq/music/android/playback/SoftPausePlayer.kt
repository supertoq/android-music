package io.github.supertoq.music.android.playback

import android.os.Handler
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.PI
import kotlin.math.cos

/**
 * Pause and play with a short soft fade, instead of the system's few milliseconds, which cut a held note off with a
 * hiss: on Pause the sound fades out over [OUT_MS] and only then stops; when it starts again it fades in over [IN_MS].
 * Every Play and Pause from the app, the notification, the widgets and a headset's keys comes through here (the
 * session's player). Unmuting with the app's mute key fades in too ([unmute]).
 *
 * The fade is the audio track's own volume, which the system applies while mixing, gliding from one value to the
 * next: no sample is changed, and at full volume (all the time between the fades) the sound is exactly as before.
 * A stream going out bit-perfect ([unchanged]) gets no fade: nothing may change it, so Pause and Play act at once there.
 *
 * Starts not asked for here (audio focus coming back, a new queue started by the service) fade in as well, as soon as
 * sound runs: the volume is never left below full once something plays.
 */
@OptIn(UnstableApi::class)
class SoftPausePlayer(player: Player, private val exo: ExoPlayer, private val unchanged: () -> Boolean) : ForwardingPlayer(player) {
    private val handler = Handler(exo.applicationLooper)
    private var step: Runnable? = null

    /** A fade-out is running, and Pause follows it. */
    private var pausing = false

    /** An unmuting that waits for the sound to be down ([unmute]). */
    private var waiting: (() -> Unit)? = null

    init {
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // Sound runs, at less than full volume and with no fade going: up to full, softly
                if (isPlaying && !pausing && step == null && exo.volume < 1f) fadeTo(1f, IN_MS)
            }
        })
    }

    override fun play() = start { super.play() }

    override fun pause() = softPause()

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (playWhenReady) start { super.setPlayWhenReady(true) } else softPause()
    }

    private fun start(action: () -> Unit) {
        val wasPausing = pausing
        cancel()
        if (unchanged()) {
            exo.volume = 1f
            action()
            return
        }
        // From silence when nothing plays; back up from where it is when it was just fading out
        if (!wasPausing && !exo.isPlaying) exo.volume = 0f
        action()
        // Still buffering: the listener fades in once sound runs
        if (exo.isPlaying) fadeTo(1f, IN_MS)
    }

    private fun softPause() {
        if (pausing) return
        cancel()
        if (unchanged() || !exo.isPlaying) {
            if (unchanged()) exo.volume = 1f
            super.pause()
            return
        }
        pausing = true
        fadeTo(0f, OUT_MS) {
            pausing = false
            // Stays silent while paused (set back to full now, the system could mix the last moment loud again):
            // the next start fades in from here
            super.pause()
        }
    }

    /**
     * Runs [action], which lifts the system's mute, and fades the sound in over [UNMUTE_MS]. The volume goes down first,
     * unheard as it is muted, and gets [DOWN_MS] to arrive; the system takes a moment to unmute as well ([UP_MS]).
     */
    fun unmute(action: () -> Unit) {
        if (unchanged() || pausing || !exo.isPlaying) {
            action()
            return
        }
        cancel()
        exo.volume = 0f
        waiting = action
        val runnable = Runnable {
            waiting = null
            step = null
            action()
            fadeTo(1f, UNMUTE_MS, UP_MS)
        }
        step = runnable
        handler.postDelayed(runnable, DOWN_MS)
    }

    private fun cancel() {
        step?.let(handler::removeCallbacks)
        step = null
        pausing = false
        // Never dropped: it would stay muted
        waiting?.let {
            waiting = null
            it()
        }
    }

    /**
     * Glides the volume from where it is to [target] over [durationMs], [delayMs] from now: a raised cosine, gentle at
     * both ends (no edge to click).
     */
    private fun fadeTo(target: Float, durationMs: Long, delayMs: Long = 0, done: (() -> Unit)? = null) {
        step?.let(handler::removeCallbacks)
        val from = exo.volume
        val startedAt = SystemClock.uptimeMillis() + delayMs
        val runnable = object : Runnable {
            override fun run() {
                val progress = ((SystemClock.uptimeMillis() - startedAt).toFloat() / durationMs).coerceIn(0f, 1f)
                val shape = ((1 - cos(progress * PI)) / 2).toFloat()
                exo.volume = from + (target - from) * shape
                if (progress < 1f) {
                    handler.postDelayed(this, STEP_MS)
                } else {
                    exo.volume = target
                    step = null
                    done?.invoke()
                }
            }
        }
        step = runnable
        runnable.run()
    }

    private companion object {
        const val OUT_MS = 150L
        const val IN_MS = 100L
        const val UNMUTE_MS = 400L
        const val DOWN_MS = 40L
        const val UP_MS = 40L
        const val STEP_MS = 10L
    }
}
