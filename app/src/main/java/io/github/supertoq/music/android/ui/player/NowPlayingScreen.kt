@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.supertoq.music.android.ui.player

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import io.github.supertoq.music.android.FORMAT_LABEL_OPACITY_DEFAULT
import io.github.supertoq.music.android.PLAYER_TEXT_SCALE_RANGE
import io.github.supertoq.music.android.LYRICS_OPACITY_DEFAULT
import io.github.supertoq.music.android.LYRICS_TEXT_SCALE_DEFAULT
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.data.LibraryTrack
import io.github.supertoq.music.android.data.Track
import io.github.supertoq.music.android.lyrics.LyricsFinder
import io.github.supertoq.music.android.lyrics.LyricsState
import io.github.supertoq.music.android.playback.AppliedGain
import io.github.supertoq.music.android.playback.PlayerConnection
import io.github.supertoq.music.android.playback.PlayerState
import io.github.supertoq.music.android.tags.AudioCodec
import io.github.supertoq.music.android.ui.components.Cover
import io.github.supertoq.music.android.ui.components.TooltipIconButton
import io.github.supertoq.music.android.ui.components.formatDuration
import io.github.supertoq.music.android.ui.library.AddRequest
import io.github.supertoq.music.android.ui.library.LocalAddToPlaylist
import io.github.supertoq.music.android.ui.library.LocalStarring
import io.github.supertoq.music.android.ui.theme.AppearanceSettings
import io.github.supertoq.music.android.ui.theme.Contrast
import io.github.supertoq.music.android.ui.theme.LocalAccent
import io.github.supertoq.music.android.ui.theme.LocalAccentOnCover

/**
 * Now playing (SPEC §9.2), full screen. [dragArea] goes on the cover (and the buttons' free space over it): a downward
 * drag there closes the screen. The cover's colors are never used for the UI.
 */
// Two modifiers on purpose: [modifier] for the screen, [dragArea] for the parts that close it on a drag
@android.annotation.SuppressLint("ModifierParameter")
@Composable
fun NowPlayingScreen(
    track: LibraryTrack?,
    details: Track?,
    gain: AppliedGain?,
    state: PlayerState,
    player: PlayerConnection,
    dragArea: Modifier,
    onClose: () -> Unit,
    onGoToArtist: (String) -> Unit,
    onGoToAlbum: (LibraryTrack) -> Unit,
    onDetails: () -> Unit,
    onQueue: () -> Unit,
    onOutputSettings: () -> Unit,
    onOutput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A Surface, not just a background: it also sets the content color (onSurface), which this
    // overlay outside the Scaffold wouldn't get otherwise (black text and icons in dark theme)
    val volumeBar = remember { VolumeBarState() }
    val context = LocalContext.current
    val preferences = (context.applicationContext as MusicApplication).preferences
    val formatPosition by preferences.formatLabelPosition.collectAsStateWithLifecycle(FormatLabelPosition.ABOVE_TITLE)
    val formatOpacity by preferences.formatLabelOpacity.collectAsStateWithLifecycle(FORMAT_LABEL_OPACITY_DEFAULT)
    // The text block's size: as chosen, but only as far as the room below the cover goes (measured here, see roomPercent)
    val textChosen by preferences.playerTextScale.collectAsStateWithLifecycle(PLAYER_TEXT_SCALE_RANGE.first)
    val textRoomStored by preferences.playerTextRoom.collectAsStateWithLifecycle(null)
    var coverAreaSpare by remember { mutableStateOf<Int?>(null) }
    var titleBlock by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val density = LocalDensity.current
    val textRoom = titleBlock?.let { (height, at) ->
        coverAreaSpare?.let { spare ->
            val spacer = if (formatPosition == FormatLabelPosition.ABOVE_TITLE) with(density) { (COVER_TO_TITLE * (at / 100f)).roundToPx() } else 0
            roomPercent(spare, height + spacer, at)
        }
    }
    val textPercent = minOf(textChosen, textRoom ?: textRoomStored ?: PLAYER_TEXT_SCALE_RANGE.first)
        .coerceIn(PLAYER_TEXT_SCALE_RANGE)
    val textScale = textPercent / 100f
    // For Settings > UI and behavior, which shows the slider only as far as it goes
    LaunchedEffect(textRoom) { textRoom?.let { if (it != textRoomStored) preferences.setPlayerTextRoom(it) } }
    val appearance by preferences.appearance.collectAsStateWithLifecycle(AppearanceSettings())
    val lyricsOpacity by preferences.lyricsOpacity.collectAsStateWithLifecycle(LYRICS_OPACITY_DEFAULT)
    val lyricsScale by preferences.lyricsTextScale.collectAsStateWithLifecycle(LYRICS_TEXT_SCALE_DEFAULT)
    val lyricsEnabled by preferences.lyricsEnabled.collectAsStateWithLifecycle(false)
    val coverStar by preferences.coverStar.collectAsStateWithLifecycle(true)
    // Switched off in Settings: nothing is shown, nothing is looked for
    LaunchedEffect(lyricsEnabled) { if (!lyricsEnabled) LyricsSession.visible = false }
    // Looked for once when a track starts (not while it plays), whether the overlay is shown or not: the menu needs to know
    val lyrics by produceState<LyricsState>(LyricsState.Loading, track?.documentUri, track?.lastModified, lyricsEnabled) {
        value = LyricsState.Loading
        if (!lyricsEnabled) { value = LyricsState.Missing; return@produceState }
        value = track
            ?.let { withContext(Dispatchers.IO) { LyricsFinder.find(context, it) } }
            ?.let { LyricsState.Found(it) }
            ?: LyricsState.Missing
    }
    Surface(modifier.fillMaxSize().closesVolumeBar(volumeBar), color = MaterialTheme.colorScheme.surface) {
    // Portrait only, as the whole app (the activity is locked to portrait)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        BoxWithConstraints(
            // What it has beyond the square cover is the room the text block can grow into
            Modifier.weight(1f).fillMaxWidth().heightIn(min = 200.dp).onSizeChanged { coverAreaSpare = it.height - it.width }.then(dragArea),
            contentAlignment = Alignment.TopCenter,
        ) {
            // From the very top, full width and square; if the space is shorter than wide, as tall as it allows (cropped), so the controls below always fit
            Box(Modifier.fillMaxWidth().height(minOf(maxWidth, maxHeight))) {
                Cover(track, RectangleShape, Modifier.fillMaxSize(), player = true)
                // The lyrics lie over the whole cover, below the handle (which still closes the player) and, for now, over the star
                if (lyricsEnabled && LyricsSession.visible) {
                    LyricsOverlay(lyrics, state, player, appearance.base, lyricsOpacity, lyricsScale, onClose = { LyricsSession.visible = false })
                }
                // Over the cover: the handle as high as it goes, the file's format at the bottom start (text only, no button;
                // the details are in the track's menu) and the star at the bottom end, unless it is switched off under
                // Settings > UI and behavior (starring stays in the three-dot menu)
                CoverHandle(onClose, Modifier.align(Alignment.TopCenter))
                // One row along the bottom edge, so the format and the star share their bottom line (the format's backdrop
                // ends where the star's disc does)
                Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.Bottom) {
                    // The format fades out while the lyrics lie over the cover, and back in when they close
                    val formatAlpha by animateFloatAsState(
                        if (lyricsEnabled && LyricsSession.visible) 0f else 1f,
                        tween(FORMAT_FADE_MS),
                        label = "formatOverLyrics",
                    )
                    Box(Modifier.weight(1f).graphicsLayer { alpha = formatAlpha }) {
                        if (details != null && formatPosition == FormatLabelPosition.COVER && formatAlpha > 0f) FormatLabel(details, formatOpacity, scale = 1f)
                    }
                    if (track != null && coverStar) StarButton(track)
                }
            }
        }
        // Part of the text block when the format stands in it, and grows with it then
        Spacer(Modifier.height(if (formatPosition == FormatLabelPosition.ABOVE_TITLE) COVER_TO_TITLE * textScale else COVER_TO_TITLE))
        // Ends in the generous bottom margin (Controls)
        Column(Modifier.padding(horizontal = 24.dp)) {
            Controls(track, details, gain, state, player, volumeBar, formatPosition, formatOpacity, textScale, { height -> titleBlock = height to textPercent }, lyricsEnabled, lyrics is LyricsState.Found, onGoToArtist, onGoToAlbum, onDetails, onQueue, onOutputSettings, onOutput)
        }
    }
    }
}

@Composable
private fun ColumnScope.Controls(
    track: LibraryTrack?,
    details: Track?,
    gain: AppliedGain?,
    state: PlayerState,
    player: PlayerConnection,
    volumeBar: VolumeBarState,
    formatPosition: FormatLabelPosition,
    formatOpacity: Int,
    textScale: Float,
    onTitleBlockHeight: (Int) -> Unit,
    lyricsEnabled: Boolean,
    hasLyrics: Boolean,
    onGoToArtist: (String) -> Unit,
    onGoToAlbum: (LibraryTrack) -> Unit,
    onDetails: () -> Unit,
    onQueue: () -> Unit,
    onOutputSettings: () -> Unit,
    onOutput: () -> Unit,
) {
    // The format between cover and title: it takes no room of its own (zero height) and is drawn in the gap above this
    // column, a fixed small distance below its top (the cover's edge), whatever its height, so the title stays where it
    // is; its edge is the text's margin
    if (details != null && formatPosition == FormatLabelPosition.ABOVE_TITLE) {
        FormatLabel(
            details,
            formatOpacity,
            scale = textScale,
            onPage = true,
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, 0) { placeable.place(0, -(COVER_TO_TITLE * textScale - FORMAT_BELOW_COVER).roundToPx()) }
            },
        )
    }
    // Title block and the track's actions: the actions button sits a little lower, below the title's line, so the
    // title can run to the right edge; artist and album stop before the button. The block keeps its height
    // Grown by textScale (Settings > UI and behavior) upward from its bottom: it lies on what follows
    Box(Modifier.fillMaxWidth().heightIn(min = 76.dp * textScale).onSizeChanged { onTitleBlockHeight(it.height) }) {
        Column(Modifier.fillMaxWidth()) {
            // A title too long for the line scrolls after a moment, pauses at its start and goes again; a new
            // track starts from the beginning
            val title = track?.displayTitle.orEmpty()
            key(title) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall.scaledBy(textScale),
                    maxLines = 1,
                    modifier = Modifier.titleMarquee(),
                )
            }
            track?.artists?.joinToString(", ")?.ifEmpty { null }?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge.scaledBy(textScale), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 48.dp))
            }
            track?.album?.ifBlank { null }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium.scaledBy(textScale), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 48.dp))
            }
        }
        // The star lies over the cover now. 4 dp to the right: the button's 48 dp touch area leaves 4 dp beside its 40 dp,
        // so its dots stand right over the volume button's symbol
        // With a larger text the button moves down as much as the title's line grew; it keeps its own size
        val titleGrowth = if (textScale == 1f) 0.dp else with(LocalDensity.current) {
            (MaterialTheme.typography.headlineSmall.lineHeight * (textScale - 1f)).toDp()
        }
        if (track != null) Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = 28.dp + titleGrowth)) { TrackActions(track, lyricsEnabled, hasLyrics, onGoToArtist, onGoToAlbum, onDetails) }
    }
    Spacer(Modifier.height(8.dp))
    val bitPerfect by (LocalContext.current.applicationContext as MusicApplication).bitPerfect.active.collectAsStateWithLifecycle()
    // The output music plays on, or would play on before anything has (SPEC-output-and-grid §A2)
    val outputs by (LocalContext.current.applicationContext as MusicApplication).outputs.system.collectAsStateWithLifecycle()
    // Queue and volume at the sides; Bit-perfect, once between them, is under the play button now (owner's request 22.12.2026)
    // Whether something in Processing is switched on, for the dot under the output icon in the volume bar. Between them,
    // the codec label where UI and behavior > Codec label says Above the seek bar: on the page, as between cover and
    // title, at its own size; the volume bar, once open, covers it
    QueueVolumeRow(volumeBar, outputs.current, rememberProcessingOn(), onOutput = onOutput, onQueue = onQueue) {
        if (details != null && formatPosition == FormatLabelPosition.ABOVE_SEEK_BAR) FormatLabel(details, formatOpacity, scale = 1f, onPage = true)
    }
    Spacer(Modifier.height(8.dp))
    // The gain actually applied, while ReplayGain is on, shown under the bar (SPEC §9.3); not with bit-perfect output
    val gainText = if (gain != null && !bitPerfect) stringResource(R.string.label_replaygain_applied, decibels(gain.db)) else null
    SeekBar(state, player, track?.durationMs, gainText)
    Spacer(Modifier.height(16.dp))
    Transport(state, player)
    // The generous bottom margin keeps a thumb on pause away from the system's navigation buttons. At its top, when the
    // file goes to the USB DAC unchanged (ReplayGain doesn't apply then, so its line under the seek bar gives way, SPEC
    // §9.3): Bit-perfect, or DoP for a DSD file (converted to PCM it is float, never bit-perfect). Within the margin, so
    // nothing moves when it comes or goes. With Settings > UI and behavior > Queue swipe on (off by default), a swipe up
    // in it opens the queue
    val queueSwipe by (LocalContext.current.applicationContext as MusicApplication).preferences.queueSwipe.collectAsStateWithLifecycle(false)
    Box(
        Modifier.fillMaxWidth().height(BOTTOM_MARGIN).then(if (queueSwipe) Modifier.swipeUpToQueue(onQueue) else Modifier),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (bitPerfect) OutputBadge(if (details?.codec == AudioCodec.DSD) R.string.label_dop else R.string.label_bit_perfect, onOutputSettings)
    }
}

/**
 * A swipe up opens the queue, as its button does (Settings > UI and behavior > Queue swipe, owner's request 23.12.2026).
 * It never takes a swipe meant for Android: a touch counts only if it starts above the bottom edge the system keeps for
 * its own gestures (Home and recent apps; with buttons, the navigation bar) and a gap of [QUEUE_SWIPE_GAP] above that
 * edge. A swipe started a little too low then opens nothing, rather than the queue in place of Home. The queue opens once
 * the finger is [QUEUE_SWIPE_DISTANCE] up or flicks up, and glides up by itself; a tap stays a tap (Bit-perfect).
 */
@Composable
private fun Modifier.swipeUpToQueue(onQueue: () -> Unit): Modifier {
    val open by rememberUpdatedState(onQueue)
    val density = LocalDensity.current
    // From the window's bottom, in px: the system's gesture edge, at least as tall as the navigation bar
    val systemEdge = maxOf(WindowInsets.systemGestures.getBottom(density), WindowInsets.navigationBars.getBottom(density))
    val node = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onGloballyPositioned { node[0] = it }.pointerInput(systemEdge) {
        val gap = QUEUE_SWIPE_GAP.toPx()
        val distance = QUEUE_SWIPE_DISTANCE.toPx()
        val flingSpeed = QUEUE_SWIPE_FLING.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // Measured in the window, so it holds wherever the room stands above the system's edge
            val coordinates = node[0]?.takeIf { it.isAttached } ?: return@awaitEachGesture
            val windowHeight = coordinates.findRootCoordinates().size.height
            if (coordinates.localToRoot(down.position).y > windowHeight - systemEdge - gap) return@awaitEachGesture
            // Up past the touch slop; a move down is not taken, the finger may still turn up
            val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, over -> if (over < 0f) change.consume() }
                ?: return@awaitEachGesture
            val velocity = VelocityTracker()
            velocity.addPosition(start.uptimeMillis, start.position)
            var opened = false
            fun openOnce() {
                if (!opened) {
                    opened = true
                    open()
                }
            }
            if (down.position.y - start.position.y >= distance) openOnce()
            val finished = verticalDrag(start.id) { change ->
                change.consume()
                velocity.addPosition(change.uptimeMillis, change.position)
                if (down.position.y - change.position.y >= distance) openOnce()
            }
            if (finished && velocity.calculateVelocity().y < -flingSpeed) openOnce()
        }
    }
}

/**
 * Bit-perfect or DoP under the play button: as small as the ReplayGain line (12 sp), in the first accent with a thin
 * frame of it (owner's request 22.12.2026). A tap opens Settings > Devices, as the chip it was did.
 */
@Composable
private fun OutputBadge(@StringRes label: Int, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val shape = RoundedCornerShape(4.dp)
    Text(
        stringResource(label),
        style = MaterialTheme.typography.bodySmall,
        color = accent,
        modifier = Modifier
            .padding(top = BADGE_GAP)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .border(1.dp, accent, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** The seek bar's played part: in the accent where Settings > Theming > Color seek bar says so, else the theme's. */
@Composable
private fun playedColor(accent: Boolean): Color = if (accent) LocalAccent.current else MaterialTheme.colorScheme.secondary

/** The seek bar's handle: a dot, centred in a box [height] tall (in Now playing the bar's tall touch area). */
@Composable
private fun SeekThumb(height: Dp) {
    Box(Modifier.size(DpSize(SEEK_DOT, height)), contentAlignment = Alignment.Center) {
        Box(Modifier.size(SEEK_DOT).background(MaterialTheme.colorScheme.primary, CircleShape))
    }
}

/** The seek bar's thin, quiet track, the played part in [played]. */
@Composable
private fun SeekTrack(state: SliderState, played: Color) {
    SliderDefaults.Track(
        sliderState = state,
        modifier = Modifier.height(4.dp),
        colors = SliderDefaults.colors(
            activeTrackColor = played,
            inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        ),
        drawStopIndicator = null,
        thumbTrackGapSize = 4.dp,
    )
}

/**
 * The seek bar as Now playing draws it, standing still at [fraction], for the preview in Settings > Theming (owner's
 * request 22.12.2026); [accentPlayed] as Color seek bar is set. Only to look at: no touch, no touch area of its own
 * (just as tall as the dot), nothing for TalkBack.
 */
@Composable
fun SeekBarPreview(accentPlayed: Boolean, fraction: Float, modifier: Modifier = Modifier) {
    val state = remember { SliderState(value = fraction) }
    val played = playedColor(accentPlayed)
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        // This Material version wants onValueChange with a state; never called, as the bar is disabled
        Slider(
            state = state,
            onValueChange = {},
            enabled = false,
            thumb = { SeekThumb(SEEK_DOT) },
            track = { current -> SeekTrack(current, played) },
            modifier = modifier.fillMaxWidth().clearAndSetSemantics {},
        )
    }
}

/** Slider with elapsed and total time; the label follows a drag, the seek happens on release. */
@Composable
private fun SeekBar(state: PlayerState, player: PlayerConnection, libraryDurationMs: Long?, gainText: String?) {
    // The played part in the accent where Settings > Theming > Color seek bar says so, else as the theme has it
    val context = LocalContext.current
    val accentPlayed by remember(context) { (context.applicationContext as MusicApplication).preferences.seekBarAccent }.collectAsStateWithLifecycle(false)
    val playedColor = playedColor(accentPlayed)
    // Read again for a new track: the previous track's position must not be drawn against the new
    // track's length
    var position by remember(state.currentId) { mutableLongStateOf(player.positionMs()) }
    val interaction = remember { MutableInteractionSource() }
    val dragged by interaction.collectIsDraggedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val touching = dragged || pressed
    val sliderState = remember { SliderState() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.currentId, state.isPlaying, lifecycle) {
        // Only while the app is on screen: in the background (screen off, another app) nothing reads the position
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                position = player.positionMs()
                if (!state.isPlaying) break
                delay(250)
            }
        }
    }
    // Right after a change of track the player doesn't know the new length yet (0): the length from
    // the library stands in, and without either the bar stays where it was instead of jumping to the end
    val known = state.durationMs.takeIf { it > 0 } ?: libraryDurationMs?.takeIf { it > 0 }
    val duration = known ?: 1
    // The player leads unless the finger does
    // The queue has ended: rewound to 0:00 (SPEC-now-playing-v2 §5.2)
    val at = if (state.ended) 0L else position
    SideEffect { if (!touching && known != null) sliderState.value = (at.toFloat() / duration).coerceIn(0f, 1f) }
    val shown = if (touching) (sliderState.value * duration).toLong() else at.coerceAtMost(duration)
    val value = stringResource(R.string.desc_seek_position, formatDuration(shown), formatDuration(known ?: 0))
    val back = stringResource(R.string.label_seek_back)
    val forward = stringResource(R.string.label_seek_forward)
    Slider(
        state = sliderState,
        onValueChange = { sliderState.value = it },
        onValueChangeFinished = {
            val target = (sliderState.value * duration).toLong()
            player.seekTo(target)
            position = target
        },
        interactionSource = interaction,
        // A dot as the handle (the box around it keeps the tall touch area) on a thin, quiet track
        thumb = { SeekThumb(SEEK_TOUCH_HEIGHT) },
        track = { current -> SeekTrack(current, playedColor) },
        modifier = Modifier.semantics {
            stateDescription = value
            customActions = listOf(
                CustomAccessibilityAction(back) { player.seekTo((position - 10_000).coerceAtLeast(0)); true },
                CustomAccessibilityAction(forward) { player.seekTo(position + 10_000); true },
            )
        },
    )
    Box(Modifier.fillMaxWidth()) {
        Row {
            Text(formatDuration(shown), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(formatDuration(known ?: 0), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Plain text, centered between the times: no longer a button
        if (gainText != null) Text(gainText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
    }
}

/**
 * The file's format as text on black at [opacity] % (Settings > UI and behavior), in the first accent color; no button
 * (the details are in the track's menu).
 *
 * @param onPage Between cover and title or above the seek bar, where the backdrop lies on the page and not on the cover
 */
@Composable
private fun FormatLabel(details: Track, opacity: Int, scale: Float, modifier: Modifier = Modifier, onPage: Boolean = false) {
    // The backdrop is as wide as the text and only a little more: it grows and shrinks with it
    val style = MaterialTheme.typography.labelLarge.scaledBy(scale)
    val label = techLabel(details)
    val ink = rememberInk(label, style)
    // Over the cover, which is dark, the chosen color. On the page the backdrop is as light or dark as its opacity
    // makes it: of the chosen color and the page's (darker on the light base) the one that stands out more from it,
    // so on the light base the color changes with the opacity (owner's decision 21.12.2026)
    val chosen = LocalAccentOnCover.current
    val page = LocalAccent.current
    val surface = MaterialTheme.colorScheme.surface
    val color = if (!onPage) chosen else remember(chosen, page, surface, opacity) {
        val backdrop = Color.Black.copy(alpha = opacity / 100f).compositeOver(surface)
        Color(Contrast.clearer(backdrop.toArgb(), chosen.toArgb(), page.toArgb()))
    }
    Text(
        label,
        color = color,
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(Color.Black.copy(alpha = opacity / 100f), RoundedCornerShape(4.dp))
            .inkBand(ink),
    )
}

/**
 * Where a text's ink lies, in px, in the font the screen draws it with: the capitals' height above the baseline,
 * the first glyph's left edge and the last one's right edge from where the text starts, its advance, and the
 * margin the backdrop keeps around it (0.15 em and 1 dp: below the baseline that is room for what reaches under it,
 * the comma in "44,1", the slash, the "p" of "Opus").
 */
private class Ink(val capHeight: Float, val left: Float, val right: Float, val advance: Float, val margin: Float)

/** The [Ink] of [text] in [style]: measured in the typeface the system resolves for it, so it fits any system font. */
@Composable
private fun rememberInk(text: String, style: TextStyle): Ink? {
    val density = LocalDensity.current
    val typeface = LocalFontFamilyResolver.current.resolve(
        fontFamily = style.fontFamily,
        fontWeight = style.fontWeight ?: FontWeight.Normal,
        fontStyle = style.fontStyle ?: FontStyle.Normal,
        fontSynthesis = style.fontSynthesis ?: FontSynthesis.All,
    ).value as? Typeface
    return remember(text, typeface, style.fontSize, style.letterSpacing, density) {
        if (!style.fontSize.isSp) return@remember null
        with(density) {
            val size = style.fontSize.toPx()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.typeface = typeface ?: Typeface.DEFAULT
                letterSpacing = when {
                    style.letterSpacing.isSp -> style.letterSpacing.toPx() / size
                    style.letterSpacing.isEm -> style.letterSpacing.value
                    else -> 0f
                }
            }
            val bounds = Rect()
            paint.getTextBounds("H", 0, 1, bounds)
            val capHeight = -bounds.top.toFloat()
            paint.getTextBounds(text, 0, text.length, bounds)
            Ink(capHeight, bounds.left.toFloat(), bounds.right.toFloat(), paint.measureText(text), 0.15f * size + 1.dp.toPx())
        }
    }
}

/**
 * Sizes the format's backdrop by the text's ink, not by its line: the line's height comes from the system font's
 * metrics, which Android may enlarge (a system update did), and the space beside the glyphs differs from letter to
 * letter. The band keeps the same margin on all four sides: above the capitals, below the baseline, and beside the
 * first and the last glyph. A text cut short ends its ink where it is cut.
 */
private fun Modifier.inkBand(ink: Ink?): Modifier = layout { measurable, constraints ->
    val loose = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
    val margin = ink?.margin?.roundToInt() ?: 1.dp.roundToPx()
    val placeable = measurable.measure(loose.offset(horizontal = -2 * margin))
    val baseline = placeable[FirstBaseline]
    if (ink == null || baseline == AlignmentLine.Unspecified) {
        // Nothing measured to go by: the text's own line, with a narrow margin
        val width = constraints.constrainWidth(placeable.width + 2 * margin)
        layout(width, placeable.height + 2 * margin) { placeable.place(margin, margin) }
    } else {
        val right = if (placeable.width < ink.advance - 1f) placeable.width.toFloat() else ink.right
        val width = constraints.constrainWidth((right - ink.left + 2 * ink.margin).roundToInt())
        val above = (ink.capHeight + ink.margin).roundToInt()
        val below = ink.margin.roundToInt()
        layout(width, above + below) { placeable.place((ink.margin - ink.left).roundToInt(), above - baseline) }
    }
}

/**
 * The star (SPEC-now-playing-v2 §3.1): follows the current track and changes made elsewhere; the
 * icon is the feedback, no snackbar. Over the cover now, on a black disc at 50 % like the format text there.
 */
@Composable
private fun StarButton(track: LibraryTrack, modifier: Modifier = Modifier) {
    val starring = LocalStarring.current ?: return
    val starred = starring.isStarred(track)
    val state = stringResource(if (starred) R.string.desc_starred else R.string.desc_not_starred)
    IconToggleButton(
        checked = starred,
        onCheckedChange = { starring.set(track, it) },
        colors = IconButtonDefaults.iconToggleButtonColors(
            // Always on the black disc over the cover: white on either base (the theme's colors turn dark on the light one)
            containerColor = OVER_COVER_CONTAINER,
            contentColor = Color.White,
            checkedContainerColor = OVER_COVER_CONTAINER,
            checkedContentColor = Color.White,
        ),
        modifier = modifier.size(40.dp).semantics { stateDescription = state },
    ) {
        Icon(
            painterResource(if (starred) R.drawable.ic_star_filled else R.drawable.ic_star),
            contentDescription = stringResource(if (starred) R.string.content_description_unstar else R.string.content_description_star),
        )
    }
}

/** Track actions (SPEC §9.4): Add to playlist, Go to artist / album, then Track details. */
@Composable
private fun TrackActions(track: LibraryTrack, lyricsEnabled: Boolean, hasLyrics: Boolean, onGoToArtist: (String) -> Unit, onGoToAlbum: (LibraryTrack) -> Unit, onDetails: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    var choosingArtist by remember(open) { mutableStateOf(false) }
    val addToPlaylist = LocalAddToPlaylist.current
    // On the dark base the groups' own color (nearly black) is lost against the black player: there they take the very
    // dark gray of the library's unselected view buttons. The light base keeps its own, set off by the shadow
    val groupColor = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) MaterialTheme.colorScheme.surfaceContainer else MenuDefaults.groupStandardContainerColor
    Box {
        TooltipIconButton(R.drawable.ic_more_horiz, stringResource(R.string.content_description_track_actions), { open = true })
        DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
            if (choosingArtist) {
                DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1), containerColor = groupColor) {
                    Text(
                        stringResource(R.string.menu_go_to_artist),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    track.artists.forEachIndexed { index, artist ->
                        Item(artist, R.drawable.ic_person, index, track.artists.size) { open = false; onGoToArtist(artist) }
                    }
                }
                return@DropdownMenuPopup
            }
            val goTo = buildList<Triple<Int, Int, () -> Unit>> {
                if (track.artists.isNotEmpty()) add(Triple(R.string.menu_go_to_artist, R.drawable.ic_person) {
                    if (track.artists.size > 1) choosingArtist = true else { open = false; onGoToArtist(track.artists.first()) }
                })
                if (!track.album.isNullOrBlank()) add(Triple(R.string.menu_go_to_album, R.drawable.ic_album) { open = false; onGoToAlbum(track) })
            }
            val groups = (if (goTo.isEmpty()) 2 else 3) + (if (lyricsEnabled) 1 else 0) // the lyrics' group is the second to last
            val starring = LocalStarring.current
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, groups), containerColor = groupColor) {
                val count = if (starring != null) 2 else 1
                Item(stringResource(R.string.menu_add_to_playlist), R.drawable.ic_playlist_add, 0, count) { open = false; addToPlaylist(AddRequest.Track(track)) }
                if (starring != null) {
                    val starred = starring.isStarred(track)
                    Item(stringResource(if (starred) R.string.menu_unstar else R.string.menu_star), if (starred) R.drawable.ic_star_filled else R.drawable.ic_star, 1, count) {
                        open = false
                        starring.set(track, !starred)
                    }
                }
            }
            Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            if (goTo.isNotEmpty()) {
                DropdownMenuGroup(shapes = MenuDefaults.groupShape(1, groups), containerColor = groupColor) {
                    goTo.forEachIndexed { index, (label, icon, action) -> Item(stringResource(label), icon, index, goTo.size, onClick = action) }
                }
                Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            }
            // Greyed out while there is nothing to show, but never while shown, so it can always be turned off
            if (lyricsEnabled) {
                DropdownMenuGroup(shapes = MenuDefaults.groupShape(groups - 2, groups), containerColor = groupColor) {
                    Item(
                        stringResource(R.string.menu_lyrics), R.drawable.ic_lyrics, 0, 1,
                        enabled = hasLyrics || LyricsSession.visible,
                        checked = LyricsSession.visible,
                    ) { open = false; LyricsSession.visible = !LyricsSession.visible }
                }
                Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            }
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(groups - 1, groups), containerColor = groupColor) {
                Item(stringResource(R.string.menu_track_details), R.drawable.ic_info, 0, 1) { open = false; onDetails() }
            }
        }
    }
}

@Composable
private fun Item(text: String, @DrawableRes icon: Int, index: Int, count: Int, enabled: Boolean = true, checked: Boolean = false, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingContent = if (checked) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(20.dp)) }
        } else null,
        enabled = enabled,
        shape = MenuDefaults.itemShape(index, count).shape,
        onClick = onClick,
    )
}

/**
 * A title's scrolling when it is too long for its line (the player and the mini player), with both
 * ends fading out over [fade] instead of being cut. The fade at the start lies outside the text's own
 * place, in the margin or gap before it, so a title at rest stays whole and in line with the texts
 * under it; [fade] is at most that gap. The text reaches [endReach] beyond its line's end as well: with
 * [fade] (the player) the end's fade lies outside too, and the text runs as far out on the left as it
 * comes in on the right; with none (the mini player, whose button follows) it fades out inside its
 * line. A title that fits its line doesn't scroll and isn't faded.
 */
@Composable
internal fun Modifier.titleMarquee(fade: Dp = TITLE_FADE, endReach: Dp = fade): Modifier {
    // A title that fits doesn't scroll, so its ends stay sharp. Written while measuring and read while drawing only.
    var scrolls by remember { mutableStateOf(false) }
    return this
        .layout { measurable, constraints ->
            val start = fade.roundToPx()
            val end = endReach.roundToPx()
            // The marquee reaches beyond the line by [fade] at the start and [endReach] at the end; its text keeps that
            // much room at each end (the padding below), so it scrolls exactly when the text is wider than the line
            val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + start + end))
            // The marquee is as wide as its text up to the width offered, so one that fills it has more text than room
            scrolls = placeable.width >= constraints.maxWidth + start + end
            layout(placeable.width - start - end, placeable.height) { placeable.place(-start, 0) }
        }
        .graphicsLayer { compositingStrategy = if (scrolls) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
        .drawWithContent {
            drawContent()
            if (!scrolls) return@drawWithContent
            val width = fade.toPx()
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = width),
                size = Size(width, size.height),
                blendMode = BlendMode.DstIn,
            )
            drawRect(
                Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - width, endX = size.width),
                topLeft = Offset(size.width - width, 0f),
                size = Size(width, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
        .basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = TITLE_PAUSE_MS, initialDelayMillis = TITLE_PAUSE_MS)
        .padding(start = fade, end = endReach)
}

/** How long a scrolling title rests at its start, before the first pass and between passes: time to read it. */
private const val TITLE_PAUSE_MS = 5000

/** How long the format on the cover takes to fade out when the lyrics open, and back in when they close. */
private const val FORMAT_FADE_MS = 250

/** The width over which a scrolling title fades out at each end, unless the place has less room. */
private val TITLE_FADE = 16.dp

/** The gap between the cover and the title block. */
private val COVER_TO_TITLE = 20.dp

/** How far below the cover's edge the format starts when it stands between cover and title. */
private val FORMAT_BELOW_COVER = 3.dp

/** The room under the play button, and how far below it Bit-perfect stands. */
private val BOTTOM_MARGIN = 48.dp
private val BADGE_GAP = 11.dp

/**
 * The queue swipe: the gap above the system's gesture edge where no swipe counts, how far up the finger opens the queue,
 * and how fast a flick up does.
 */
private val QUEUE_SWIPE_GAP = 12.dp
private val QUEUE_SWIPE_DISTANCE = 24.dp
private val QUEUE_SWIPE_FLING = 700.dp

/** The seek bar's handle, and the height of the touch area around it in Now playing. */
private val SEEK_DOT = 14.dp
private val SEEK_TOUCH_HEIGHT = 44.dp

/** [this] with its sizes times [factor] (sp only); unchanged at 1, so 100 % is exactly the style itself. */
private fun TextStyle.scaledBy(factor: Float): TextStyle = if (factor == 1f) this else copy(
    fontSize = if (fontSize.isSp) fontSize * factor else fontSize,
    lineHeight = if (lineHeight.isSp) lineHeight * factor else lineHeight,
    letterSpacing = if (letterSpacing.isSp) letterSpacing * factor else letterSpacing,
)

/**
 * How large the text block could get, in percent, measured while it is drawn at [at] percent: [spare] px left beside the
 * square cover, [block] px the part that grows. The block grows at most in proportion to its size (a larger font gets a
 * little less from Android's own font scaling, never more), so this never asks for more room than there is; a cover
 * already cut short ([spare] below zero) brings it down. Below 100 nothing grows.
 */
private fun roomPercent(spare: Int, block: Int, at: Int): Int =
    if (block <= 0) PLAYER_TEXT_SCALE_RANGE.first
    else floor(at * (1f + spare.toFloat() / block)).toInt().coerceAtLeast(PLAYER_TEXT_SCALE_RANGE.first)
