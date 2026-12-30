@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)

package io.github.supertoq.music.android.ui.player

import android.content.Context
import android.database.ContentObserver
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.playback.AudioOutput
import io.github.supertoq.music.android.playback.PlayerConnection
import io.github.supertoq.music.android.playback.PlayerState
import io.github.supertoq.music.android.playback.SoftUnmute
import io.github.supertoq.music.android.ui.settings.outputIcon
import io.github.supertoq.music.android.ui.settings.outputName

private val MODE_BUTTON = 48.dp

/** The space around the group (between it and shuffle/repeat) and between its buttons. */
private val ROW_GAP = 8.dp
private val GROUP_GAP = 8.dp

/**
 * Previous, play and next while pressed: a square with very large round corners, 35 % of its height (50 % would be
 * round again), so it keeps little of its corners and stays in proportion at any size.
 */
private val PRESSED_SHAPE = RoundedCornerShape(percent = 35)

/** The largest play gets; every transport button is square at rest. */
private val MAX_PLAY = 96.dp

/**
 * The play button's colour: about 5 L* nearer the page than the theme's primary (#FFFFFF and #111111), a smaller step
 * than the Volume page's slider, as the area is smaller; on the dark theme about an eighth less light.
 */
@Composable
private fun playColor(): Color = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) PLAY_DARK else PLAY_LIGHT
private val PLAY_DARK = Color(0xFFF0F0F0)
private val PLAY_LIGHT = Color(0xFF1A1A1A)

/** Previous and next against play: smaller squares, 72 to 96. */
private const val SIDE_RATIO = 0.75f

/**
 * Shuffle – previous – play – next – repeat in one mirrored row (§2). Previous, play and next form a
 * ButtonGroup side by side, each square at rest:
 * play as large as the row allows, up to [MAX_PLAY], previous and next [SIDE_RATIO] of it. Widths
 * are weighted by size, so the pressed one widens and its neighbours give way (animateWidth on all
 * three) and all come back square; each takes its own shape on press. Play is a toggle, round
 * both paused and playing; all three take [PRESSED_SHAPE] while pressed.
 */
@Composable
fun Transport(state: PlayerState, player: PlayerConnection) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val play = ((maxWidth - MODE_BUTTON * 2 - ROW_GAP * 2 - GROUP_GAP * 2) / (1 + SIDE_RATIO * 2)).coerceAtMost(MAX_PLAY)
    val side = play * SIDE_RATIO
    Row(
        modifier = Modifier.fillMaxWidth().height(play),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shuffleState = stringResource(if (state.shuffle) R.string.desc_on else R.string.desc_off)
        ModeToggle(state.shuffle, R.drawable.ic_shuffle, stringResource(R.string.content_description_shuffle), shuffleState) { player.setShuffle(it) }

        val previous = remember { MutableInteractionSource() }
        val playPause = remember { MutableInteractionSource() }
        val next = remember { MutableInteractionSource() }
        val endReason = stringResource(R.string.desc_end_of_queue)
        // Weights as the sizes, in a group exactly as wide as the three squares: square at rest. The
        // group stretches its buttons to its height, so previous and next wrap theirs, centred
        ButtonGroup(
            overflowIndicator = {},
            horizontalArrangement = Arrangement.spacedBy(GROUP_GAP),
            modifier = Modifier.width(play + side * 2 + GROUP_GAP * 2).height(play),
        ) {
            customItem(
                buttonGroupContent = {
                    SkipButton(R.drawable.ic_skip_previous, stringResource(R.string.content_description_previous), previous, Modifier.animateWidth(previous).weight(SIDE_RATIO).wrapContentHeight().height(side)) {
                        player.previous()
                    }
                },
                menuContent = {},
            )
            customItem(
                buttonGroupContent = {
                    val (icon, label) = when {
                        state.ended -> R.drawable.ic_replay to R.string.content_description_replay
                        state.isPlaying -> R.drawable.ic_pause to R.string.content_description_pause
                        else -> R.drawable.ic_play_arrow to R.string.content_description_play
                    }
                    FilledIconToggleButton(
                        checked = state.isPlaying,
                        onCheckedChange = { if (state.ended) player.playFromStart() else player.togglePlayPause() },
                        // Round paused and playing; only while pressed it takes the rounded square, so a tap still morphs
                        shapes = IconButtonDefaults.toggleableShapes(
                            shape = CircleShape,
                            pressedShape = PRESSED_SHAPE,
                            checkedShape = CircleShape,
                        ),
                        // The same colours and shape playing or paused: the icon tells them apart. The button a little
                        // softer than the theme's pure primary, which glares on so large a circle
                        colors = IconButtonDefaults.filledIconToggleButtonColors(
                            containerColor = playColor(),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            checkedContainerColor = playColor(),
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        interactionSource = playPause,
                        modifier = Modifier.animateWidth(playPause).weight(1f).fillMaxHeight(),
                    ) {
                        Icon(painterResource(icon), contentDescription = stringResource(label), modifier = Modifier.size(40.dp))
                    }
                },
                menuContent = {},
            )
            customItem(
                buttonGroupContent = {
                    SkipButton(
                        R.drawable.ic_skip_next,
                        stringResource(R.string.content_description_next),
                        next,
                        Modifier.animateWidth(next).weight(SIDE_RATIO).wrapContentHeight().height(side).semantics { if (state.ended) stateDescription = endReason },
                        enabled = state.hasNext,
                    ) { player.next() }
                },
                menuContent = {},
            )
        }

        val (repeatIcon, repeatState) = when (state.repeatMode) {
            Player.REPEAT_MODE_ALL -> R.drawable.ic_repeat_filled to R.string.desc_repeat_all
            Player.REPEAT_MODE_ONE -> R.drawable.ic_repeat_one to R.string.desc_repeat_one
            else -> R.drawable.ic_repeat to R.string.desc_repeat_off
        }
        ModeToggle(state.repeatMode != Player.REPEAT_MODE_OFF, repeatIcon, stringResource(R.string.content_description_repeat), stringResource(repeatState)) { player.cycleRepeat() }
    }
}

/** Previous or next: a tonal icon button of the group, round, [PRESSED_SHAPE] while pressed; [modifier] sizes it. */
@Composable
private fun SkipButton(
    @DrawableRes icon: Int,
    label: String,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(shape = CircleShape, pressedShape = PRESSED_SHAPE),
        interactionSource = interactionSource,
        modifier = modifier,
    ) {
        Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(32.dp))
    }
}

@Composable
private fun ModeToggle(checked: Boolean, @DrawableRes icon: Int, label: String, state: String, onChange: (Boolean) -> Unit) {
    IconToggleButton(
        checked = checked,
        onCheckedChange = onChange,
        colors = IconButtonDefaults.iconToggleButtonColors(
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        shapes = IconButtonDefaults.toggleableShapes(),
        modifier = Modifier.size(MODE_BUTTON).semantics { stateDescription = state },
    ) {
        Icon(painterResource(icon), contentDescription = label)
    }
}

/** The system media volume (STREAM_MUSIC), followed live: hardware keys and other apps included (§4.2). */
@Stable
class MediaVolume internal constructor(private val audio: AudioManager) {
    val min = audio.getStreamMinVolume(AudioManager.STREAM_MUSIC)
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val fixed = audio.isVolumeFixed
    var index by mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        private set
    var muted by mutableStateOf(audio.isStreamMute(AudioManager.STREAM_MUSIC))
        private set

    internal fun refresh() {
        index = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        muted = audio.isStreamMute(AudioManager.STREAM_MUSIC)
    }

    /** Without the system's volume panel (flag 0). */
    fun set(value: Int) {
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, value.coerceIn(min, max), 0)
        refresh()
    }

    /**
     * The mute key: mutes, or brings back the volume there was. While muted Android gives the lowest step for any
     * volume, so where it really stands shows only after unmuting. If that is the lowest step, unmuting alone leaves
     * the sound off: then the key brings it back at least 1 % up, as one step or, on a volume of more than 100 steps,
     * the few that make 1 %. What plays fades in.
     */
    fun toggleMute() {
        refresh()
        if (silent) {
            SoftUnmute(::unmute)
        } else {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            refresh()
        }
    }

    private fun unmute() {
        refresh()
        if (muted) audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
        refresh()
        if (index <= min && max > min) audio.setStreamVolume(AudioManager.STREAM_MUSIC, (min + stepsForOnePercent).coerceAtMost(max), 0)
        refresh()
    }

    /** How many steps make at least 1 % of the range: one on most phones (15 to 100 steps), more on finer volumes. */
    private val stepsForOnePercent: Int get() = ceil((max - min) / 100f).toInt().coerceAtLeast(1)

    val silent: Boolean get() = muted || index <= min
    val percent: Int get() = if (max == min) 100 else ((index - min) * 100f / (max - min)).roundToInt()

    /** It lowers the sound: below its highest step (0 dB) or muted; a fixed volume never does. */
    val attenuates: Boolean get() = !fixed && (muted || index < max)

    /**
     * What the step means in dB on the output music plays through now, from that output's volume curve (the maker's,
     * one for each kind of output); null at the lowest step, which has no figure, or when the system gives none. With
     * Bluetooth's absolute volume the headphones lower the sound themselves: then it is the level asked for.
     */
    fun decibels(): Float? {
        if (index <= min) return null
        val output = audio.getAudioDevicesForAttributes(MEDIA).firstOrNull() ?: return null
        return runCatching { audio.getStreamVolumeDb(AudioManager.STREAM_MUSIC, index, output.type) }.getOrNull()?.takeIf { it.isFinite() }
    }

    /** volume_off (muted or 0), volume_down (≤ 50 %), volume_up (§4.1). */
    @get:DrawableRes
    val icon: Int get() = when {
        silent -> R.drawable.ic_volume_off
        percent <= 50 -> R.drawable.ic_volume_down
        else -> R.drawable.ic_volume_up
    }
}

private val MEDIA = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()

@Composable
fun rememberMediaVolume(): MediaVolume {
    val context = LocalContext.current
    val volume = remember { MediaVolume(context.getSystemService(Context.AUDIO_SERVICE) as AudioManager) }
    DisposableEffect(volume) {
        // Volume changes are written to the system settings, so an observer sees keys and other apps
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = volume.refresh()
        }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        volume.refresh()
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return volume
}

/** What lies over the cover (the star, the file's format): black at 56 % opacity, so the cover shows through. */
internal val OVER_COVER_CONTAINER = Color.Black.copy(alpha = 0.56f)

/**
 * The dot under the output icon: 4 dp, its top 33 dp down the 40 dp button, 2 dp under the lowest of the output icons
 * (the speaker's ends 30.8 dp down: 8 dp to the icon's square, 22.8 dp within it).
 */
private val SOUND_DOT = 4.dp
private val SOUND_DOT_TOP = 33.dp

/** How long the volume bar stays after the last touch (§4.2; 10 s). */
private const val VOLUME_BAR_MS = 10_000L

/** Whether the volume bar is open and where it is, shared with the screen that closes it on outside taps. */
@Stable
class VolumeBarState {
    var open by mutableStateOf(false)
    internal var touched by mutableIntStateOf(0)
    internal var bounds by mutableStateOf(Rect.Zero)
}

/**
 * For the whole now-playing screen: a tap anywhere outside the open volume bar closes it (§4.2).
 * Seen before the children and not taken, so the tap still does what it does there.
 */
fun Modifier.closesVolumeBar(state: VolumeBarState): Modifier = composed {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    onGloballyPositioned { coordinates = it }.pointerInput(state.open) {
        if (!state.open) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val at = coordinates?.localToRoot(down.position) ?: return@awaitEachGesture
            if (!state.bounds.contains(at)) state.open = false
        }
    }
}

/**
 * Queue (start) and Volume (end), [middle] between them; Volume grows into the volume bar (§4), which closes on Back, a tap
 * outside it, or 6 s after the last touch. The output music plays on is a button of that bar
 * (over SPEC-output-and-grid §A2: the row keeps its symmetry); the
 * equaliser is reached from the output's page, its stage there.
 */
@Composable
fun QueueVolumeRow(
    bar: VolumeBarState,
    output: AudioOutput?,
    /** Whether something in Processing is switched on: the dot under the output icon; null, no dot. */
    processingOn: Boolean?,
    onOutput: () -> Unit,
    onQueue: () -> Unit,
    modifier: Modifier = Modifier,
    middle: @Composable () -> Unit = {},
) {
    val volume = rememberMediaVolume()
    val open = bar.open
    BackHandler(enabled = open) { bar.open = false }
    LaunchedEffect(open, bar.touched) {
        if (open) {
            delay(VOLUME_BAR_MS)
            bar.open = false
        }
    }
    val fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    SharedTransitionLayout(modifier.fillMaxWidth().height(48.dp)) {
        AnimatedContent(open, transitionSpec = { fadeIn(fadeInSpec) togetherWith fadeOut(fadeOutSpec) }, label = "volume") { isOpen ->
            val shared = Modifier.sharedBounds(rememberSharedContentState("volume"), this@AnimatedContent)
            if (!isOpen) {
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = onQueue, modifier = Modifier.size(40.dp)) {
                        Icon(painterResource(R.drawable.ic_queue_music), contentDescription = stringResource(R.string.content_description_queue))
                    }
                    Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { middle() }
                    FilledTonalIconButton(onClick = { bar.open = true; bar.touched++ }, modifier = shared.size(40.dp)) {
                        Icon(painterResource(volume.icon), contentDescription = stringResource(R.string.content_description_volume))
                    }
                }
            } else {
                VolumeBar(
                    volume,
                    output,
                    processingOn,
                    onTouch = { bar.touched++ },
                    onOutput = { bar.open = false; onOutput() },
                    modifier = shared.onGloballyPositioned { bar.bounds = it.boundsInRoot() },
                )
            }
        }
    }
}

/**
 * The small line at the top edge of the cover, like a sheet's drag handle: the screen closes with a tap on it too
 * (or with a downward drag on the cover, or Back).
 */
@Composable
fun CoverHandle(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(width = 64.dp, height = 24.dp).clickable(onClickLabel = stringResource(R.string.content_description_close_now_playing), onClick = onClose),
        contentAlignment = Alignment.TopCenter,
    ) {
        // 1 dp below the cover's top edge
        Box(Modifier.padding(top = 1.dp).size(width = 32.dp, height = 4.dp).background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(2.dp)))
    }
}

/**
 * The pill (§4.2): mute, the volume slider and the output music plays on – the device's kind as its
 * icon, its name for TalkBack; opens the output's page, which leads on to ReplayGain, DSD and the
 * equaliser (no equaliser button of its own here, over SPEC-equalizer §2.2).
 * The slider looks as chosen under Settings > Interface and behavior > Volume slider ([VolumeSliderStyle]); with marks
 * or
 * segments, each one passed is a tick to the finger, as on the System volume page.
 */
@Composable
private fun VolumeBar(volume: MediaVolume, output: AudioOutput?, processingOn: Boolean?, onTouch: () -> Unit, onOutput: () -> Unit, modifier: Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(8.dp), modifier = modifier.fillMaxWidth().height(48.dp)) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!volume.fixed) {
                IconButton(onClick = { volume.toggleMute(); onTouch() }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        painterResource(volume.icon),
                        contentDescription = stringResource(if (volume.muted) R.string.content_description_unmute else R.string.content_description_mute),
                    )
                }
            }
            val context = LocalContext.current
            val style by remember(context) { (context.applicationContext as MusicApplication).preferences.volumeSlider }
                .collectAsStateWithLifecycle(VolumeSliderStyle.CAPSULE)
            // A tick on each mark only where Interface and behavior > Volume slider > Ticks on each mark is on (off by
            // default)
            val ticks by remember(context) { (context.applicationContext as MusicApplication).preferences.volumeTicks }
                .collectAsStateWithLifecycle(false)
            val view = LocalView.current
            val range = volume.min.toFloat()..volume.max.toFloat()
            fun fraction(value: Float): Float = if (range.endInclusive > range.start) (value - range.start) / (range.endInclusive - range.start) else 0f
            val slider = remember(volume.min, volume.max) {
                SliderState(value = volume.index.toFloat(), steps = (volume.max - volume.min - 1).coerceAtLeast(0), trackRange = range)
            }
            // The system leads (keys, other apps) unless the finger does
            LaunchedEffect(volume.index) { slider.value = volume.index.toFloat() }
            val percent = stringResource(R.string.desc_volume_percent, volume.percent)
            val fixedReason = stringResource(R.string.desc_volume_fixed)
            val label = stringResource(R.string.content_description_volume)
            val interaction = remember { MutableInteractionSource() }
            Slider(
                state = slider,
                onValueChange = { value ->
                    val before = style.lit(fraction(slider.value))
                    slider.value = value
                    volume.set(value.roundToInt())
                    onTouch()
                    if (ticks && style.lit(fraction(value)) != before) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                },
                enabled = !volume.fixed,
                interactionSource = interaction,
                // The handle is drawn with the track; this empty box keeps its touch area and the track's inset
                thumb = { Box(Modifier.size(width = 20.dp, height = 32.dp)) },
                track = { current ->
                    VolumeTrack(
                        style,
                        fraction(current.value),
                        lit = !volume.muted && volume.index > volume.min,
                        muted = volume.muted,
                        enabled = !volume.fixed,
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .semantics {
                        contentDescription = label
                        stateDescription = if (volume.fixed) fixedReason else percent
                    },
            )
            // Always there: it is the way to the output page and, from it, to the equaliser; while Android names no
            // output (it may, for a moment) a generic icon. In the text's colour: white on the dark base, dark on the
            // light
            // one; the mute button keeps the icon buttons' grey
            IconButton(onClick = onOutput, modifier = Modifier.size(40.dp)) {
                Box(Modifier.size(40.dp)) {
                    if (output != null) {
                        Icon(painterResource(outputIcon(output.kind)), contentDescription = stringResource(R.string.content_description_output, outputName(output)), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.align(Alignment.Center))
                    } else {
                        Icon(painterResource(R.drawable.ic_devices), contentDescription = stringResource(R.string.title_output), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.align(Alignment.Center))
                    }
                    // Whether something in Processing is switched on: the second accent
                    // itself if so (the colour of the Processing node's icon; its container is only a faint tint of
                    // it),
                    // the unlit grey of the slider if not. Under the middle of the icon's square, the same place for
                    // every output's icon, clear of the lowest of them (the speaker's)
                    if (processingOn != null) {
                        val color = if (processingOn) MaterialTheme.colorScheme.tertiary else volumeOffColor()
                        Box(Modifier.align(Alignment.TopCenter).padding(top = SOUND_DOT_TOP).size(SOUND_DOT).background(color, CircleShape))
                    }
                }
            }
        }
    }
}
