@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)

package io.github.supertoq.music.android.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.exp
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import androidx.core.text.htmlEncode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.SHEET_FOLLOW_STEPS
import io.github.supertoq.music.android.SHEET_FOLLOW_DEFAULT
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.about.WhatsNew
import io.github.supertoq.music.android.data.LibraryTrack
import io.github.supertoq.music.android.library.Albums
import io.github.supertoq.music.android.library.Artists
import io.github.supertoq.music.android.playback.PlaybackProblem
import io.github.supertoq.music.android.ui.components.LocalBottomOverlay
import io.github.supertoq.music.android.ui.components.LocalCovered
import io.github.supertoq.music.android.ui.components.TrackNavigation
import io.github.supertoq.music.android.ui.components.formatCount
import io.github.supertoq.music.android.ui.library.AddRequest
import io.github.supertoq.music.android.ui.library.AlbumScreen
import io.github.supertoq.music.android.ui.library.ArtistScreen
import io.github.supertoq.music.android.ui.library.ArtistList
import io.github.supertoq.music.android.ui.library.ArtistListScreen
import io.github.supertoq.music.android.ui.library.ArtistTracksScreen
import io.github.supertoq.music.android.ui.library.BrowseViewModel
import io.github.supertoq.music.android.ui.library.GenreScreen
import io.github.supertoq.music.android.ui.library.LibraryScreen
import io.github.supertoq.music.android.ui.library.LibraryView
import io.github.supertoq.music.android.ui.library.LocalAddToPlaylist
import io.github.supertoq.music.android.ui.library.LocalStarring
import io.github.supertoq.music.android.ui.library.PlaylistActionsHost
import io.github.supertoq.music.android.ui.library.PlaylistScreen
import io.github.supertoq.music.android.ui.library.Starring
import io.github.supertoq.music.android.ui.player.FileScreen
import io.github.supertoq.music.android.ui.player.LevelScreen
import io.github.supertoq.music.android.ui.player.MiniPlayer
import io.github.supertoq.music.android.ui.player.NowPlayingScreen
import io.github.supertoq.music.android.ui.player.OutputPathScreen
import io.github.supertoq.music.android.ui.player.PlayerViewModel
import io.github.supertoq.music.android.ui.player.QueueSheet
import io.github.supertoq.music.android.ui.player.TrackDetailsScreen
import io.github.supertoq.music.android.ui.player.VolumeScreen
import io.github.supertoq.music.android.ui.search.SearchScreen
import io.github.supertoq.music.android.ui.search.SearchViewModel
import io.github.supertoq.music.android.ui.settings.AboutScreen
import io.github.supertoq.music.android.ui.settings.AppLicenseScreen
import io.github.supertoq.music.android.ui.settings.BackupScreen
import io.github.supertoq.music.android.ui.settings.CrossfeedScreen
import io.github.supertoq.music.android.ui.settings.DevicePresetScreen
import io.github.supertoq.music.android.ui.settings.DeviceScreen
import io.github.supertoq.music.android.ui.settings.EqualizerScreen
import io.github.supertoq.music.android.ui.settings.FolderScreen
import io.github.supertoq.music.android.ui.settings.AppearanceScreen
import io.github.supertoq.music.android.ui.settings.DisplayBehaviorScreen
import io.github.supertoq.music.android.ui.settings.LyricsSettingsScreen
import io.github.supertoq.music.android.ui.settings.LanguageScreen
import io.github.supertoq.music.android.ui.settings.LibraryMessage
import io.github.supertoq.music.android.ui.settings.LibraryMessages
import io.github.supertoq.music.android.ui.settings.LibrarySettingsScreen
import io.github.supertoq.music.android.ui.settings.LibraryViewModel
import io.github.supertoq.music.android.ui.settings.LibraryViewsScreen
import io.github.supertoq.music.android.ui.settings.LicensesScreen
import io.github.supertoq.music.android.ui.settings.OutputScreen
import io.github.supertoq.music.android.ui.settings.PlaybackSettingsScreen
import io.github.supertoq.music.android.ui.settings.ResetScreen
import io.github.supertoq.music.android.ui.settings.SettingsRootScreen
import io.github.supertoq.music.android.ui.settings.WhatsNewScreen

/** The app's shell: one back stack per navigation bar destination, the bottom block, snackbars. */
@Composable
fun MusicApp(openNowPlaying: Int = 0, openPlaylist: Pair<Int, Long> = 0 to -1L, tintSystemBars: Boolean = true) {
    val app = LocalContext.current.applicationContext as MusicApplication
    val library: LibraryViewModel = viewModel { LibraryViewModel(app) }
    val browse: BrowseViewModel = viewModel { BrowseViewModel(app) }
    // The lists sort and name their sections in the app's language, also after it was changed (the model outlives the activity)
    val listLocaleTag = stringResource(R.string.app_locale)
    LaunchedEffect(listLocaleTag) { browse.setListLocale(Locale.forLanguageTag(listLocaleTag)) }
    // Various artists, when treated as an artist, take their name in the app's language too
    val variousName = stringResource(R.string.label_various_artists)
    LaunchedEffect(variousName) { app.library.setVariousName(variousName) }
    val playerModel: PlayerViewModel = viewModel { PlayerViewModel(app) }
    val search: SearchViewModel = viewModel { SearchViewModel(app) }
    val playerState by playerModel.state.collectAsStateWithLifecycle()
    val currentTrack by playerModel.current.collectAsStateWithLifecycle()
    val currentDetails by playerModel.details.collectAsStateWithLifecycle()
    val currentGain by playerModel.gain.collectAsStateWithLifecycle()
    val summary by library.summary.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(Tab.LIBRARY) }
    val stacks: Map<Tab, NavBackStack<NavKey>> = Tab.entries.associateWith { rememberNavBackStack(it.root) }
    // Kept here, outside the tab's content, so a tab's pages keep their state while another tab shows
    val decorators = Tab.entries.associateWith { rememberSaveableStateHolderNavEntryDecorator<NavKey>() }
    val stack = stacks.getValue(tab)

    // A destination's root goes back to Library, Library's root leaves the app (§3.1)
    BackHandler(enabled = tab != Tab.LIBRARY && stack.size == 1) { tab = Tab.LIBRARY }

    // Now playing: a sheet over everything, opened from the mini player. [sheet] is how far down it is, as a share of its
    // height: 0 open, 1 closed (below the screen, out of the composition). A drag, predictive back and the glides all
    // move this one value; the sheet's position and its transparency are worked out from it
    val scope = rememberCoroutineScope()
    val sheet = remember { Animatable(1f) }
    // Where the sheet is headed: open (or opening) or not. Back and the mini player go by this
    var playerOpen by remember { mutableStateOf(false) }
    // On screen at all (fully closed it is left out)
    val playerShown by remember { derivedStateOf { sheet.value < 1f } }
    // Open and at rest: the mini player under it is left out then, and the bars beside a playing track stand still
    val playerCovers by remember { derivedStateOf { playerOpen && sheet.value <= 0f } }
    var sheetHeight by remember { mutableIntStateOf(0) }
    var detailsOpen by rememberSaveable { mutableStateOf(false) }
    // The equaliser over now playing, from the output page's Equalizer step or a device's page
    var equalizerOpen by rememberSaveable { mutableStateOf(false) }
    // Opened from a device's page rather than the output page
    var equalizerForDevice by rememberSaveable { mutableStateOf(false) }
    // A settings page shown over now playing: "output" or "playback" (from a chip), PLAYBACK_AT_DSD (the output page's DSD step), DEVICE_PAGE + key,
    // CROSSFEED_PAGE + key, LEVEL_PAGE, LEVEL_EQUALIZER, LEVEL_REPLAYGAIN, FILE_PAGE, VOLUME_PAGE
    var settingsOpen by rememberSaveable { mutableStateOf<String?>(null) }
    var queueOpen by rememberSaveable { mutableStateOf(false) }
    // The output details over now playing, from the volume bar (SPEC-output-and-grid §A4, a page as the equaliser's)
    var outputOpen by rememberSaveable { mutableStateOf(false) }
    // A device's page opened from the output details: Back returns there, not to the Devices page
    var deviceFromPlayer by rememberSaveable { mutableStateOf(false) }
    // A crossfeed page over the output details: opened from its device's page (Back returns there) or from the Crossfeed step
    var crossfeedFromDevice by rememberSaveable { mutableStateOf(false) }
    // Add to playlist and Save as playlist, shown over everything (SPEC-playlists §7, §8)
    var addRequest by remember { mutableStateOf<AddRequest?>(null) }
    var queueToSave by remember { mutableStateOf<List<LibraryTrack>?>(null) }
    val queue by playerModel.queue.collectAsStateWithLifecycle()
    val tracksByUri by playerModel.tracks.collectAsStateWithLifecycle()
    val hasQueue = playerState.queueSize > 0
    // The glide to open or closed, from wherever the sheet is (a running glide or drag is taken over)
    fun glide(open: Boolean) = scope.launch {
        playerOpen = open
        sheet.animateTo(if (open) 0f else 1f, tween(if (open) OPEN_MS else CLOSE_MS, easing = SETTLE_EASING))
    }
    fun openNowPlaying() = glide(true)
    fun closeNowPlaying(): Job {
        detailsOpen = false; equalizerOpen = false; settingsOpen = null; queueOpen = false; outputOpen = false
        return glide(false)
    }
    // Asked for by the notification or a widget. From a widget the process may only just have started, with
    // the queue still being restored: the request waits a moment for it rather than being dropped
    val hasQueueNow by rememberUpdatedState(hasQueue)
    LaunchedEffect(openNowPlaying) {
        if (openNowPlaying > 0 && withTimeoutOrNull(OPEN_WAIT_MS) { snapshotFlow { hasQueueNow }.first { it } } != null) glide(true)
    }
    LaunchedEffect(hasQueue) {
        if (!hasQueue) {
            playerOpen = false
            sheet.snapTo(1f)
        }
    }
    // The pages over now playing go with it: closed by an emptied queue, or not open after the activity was made again
    // (they are saved, now playing isn't), they would otherwise be back the next time it opens
    LaunchedEffect(Unit) {
        snapshotFlow { playerOpen || playerShown }.collect { open ->
            if (!open) {
                detailsOpen = false
                equalizerOpen = false
                settingsOpen = null
                queueOpen = false
                outputOpen = false
            }
        }
    }
    val flingSpeed = with(LocalDensity.current) { 700.dp.toPx() }
    // How far the sheet must be down when the finger lets go for it to close (without a flick)
    val closeDistance = with(LocalDensity.current) { CLOSE_DISTANCE.toPx() }
    val dragVelocity = remember { VelocityTracker() }
    // Settings > Interface and behavior > Now playing swipe; a gesture takes the step in force when it starts
    val sheetFollowStep by app.preferences.sheetFollow.collectAsStateWithLifecycle(SHEET_FOLLOW_DEFAULT)
    // The nodes the gestures sit on: the cover (it moves down with the sheet) and the mini player
    val dragNode = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val miniDragNode = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // The sheet on a finger, in both directions: a swipe down on the cover closes now playing, a swipe up on the mini
    // player pulls it out. The sheet follows the finger a little more slowly than it moves (its step's resistance) and
    // runs softly after it (its follow time), and after letting go it glides to the end or back; a quick flick decides at once.
    // A hand laid on it while it still glides takes it over from where it is
    fun sheetDrag(node: Array<LayoutCoordinates?>): Modifier = Modifier
        .onGloballyPositioned { node[0] = it }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // The finger is followed in the window's coordinates, not the node's own: the cover moves down with the
                // sheet, so its own coordinates would swallow part of the finger's way
                fun windowY(position: Offset): Float = node[0]?.takeIf { it.isAttached }?.localToRoot(position)?.y ?: position.y
                val height = sheetHeight.toFloat()
                if (height <= 0f) return@awaitEachGesture
                // Nothing to do: a swipe up on a sheet fully open, or one down on the mini player with the sheet closed
                val atOpen = !sheet.isRunning && sheet.value <= 0f
                val atClosed = !sheet.isRunning && sheet.value >= 1f
                var nothingToDo = false
                val slop = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                    if ((atOpen && over < 0f) || (atClosed && over > 0f)) nothingToDo = true else change.consume()
                } ?: return@awaitEachGesture
                if (nothingToDo) return@awaitEachGesture
                val follow = SheetFollow.of(sheetFollowStep)
                // From where the sheet is now (it may be gliding): it never jumps. Started closed = pulled out from the mini player
                val start = sheet.value
                val opening = start >= 1f
                // Pulled from the mini player: the sheet's top first glides up to the mini player's top, where the finger
                // is, and follows it from there (it starts below the mini player and the navigation bar)
                val from = if (opening) node[0]?.takeIf { it.isAttached }?.positionInRoot()?.y?.let { (it / height).coerceIn(0f, 1f) } ?: start else start
                val maxDrag = height / follow.resistance
                val baseDrag = from * maxDrag
                val originY = windowY(slop.position)
                dragVelocity.resetTracking()
                dragVelocity.addPosition(slop.uptimeMillis, Offset(0f, originY))
                // Where the finger would have the sheet; the sheet itself runs after it, so a shaking hand doesn't shake it
                var progress = from
                var settled = false
                val follower = scope.launch {
                    // A glide still running stops where it is
                    sheet.stop()
                    var shown = sheet.value
                    var last = withFrameNanos { it }
                    while (true) {
                        val now = withFrameNanos { it }
                        val seconds = (now - last) / 1_000_000_000f
                        last = now
                        // A fixed share of the remaining way per time (not per frame), so it is the same on 60 and 120 Hz
                        val next = if (abs(progress - shown) < 0.0005f) progress else shown + (progress - shown) * (1f - exp(-seconds / follow.seconds))
                        if (next != shown) {
                            shown = next
                            sheet.snapTo(shown)
                        }
                    }
                }
                fun settle(close: Boolean) {
                    settled = true
                    scope.launch {
                        // From where the sheet is, not from where the finger was
                        follower.cancelAndJoin()
                        playerOpen = !close
                        sheet.animateTo(if (close) 1f else 0f, tween(if (close) CLOSE_MS else if (opening) OPEN_MS else BACK_MS, easing = SETTLE_EASING))
                    }
                }
                // Pulled out far enough (from the mini player's top) or down far enough for the sheet to go on by itself
                fun farEnough(): Boolean = if (opening) (from - progress) * height > closeDistance else progress * height > closeDistance
                try {
                    // Within 0 and the full way: a finger that goes on past it and turns back is followed at once
                    val finished = verticalDrag(slop.id) { change ->
                        change.consume()
                        val y = windowY(change.position)
                        dragVelocity.addPosition(change.uptimeMillis, Offset(0f, y))
                        progress = ((baseDrag + (y - originY)).coerceIn(0f, maxDrag) * follow.resistance / height).coerceIn(0f, 1f)
                    }
                    val speed = dragVelocity.calculateVelocity().y
                    val close = if (opening) {
                        !(finished && (speed < -flingSpeed || (speed < flingSpeed && farEnough())))
                    } else {
                        finished && (speed > flingSpeed || (speed > -flingSpeed && farEnough()))
                    }
                    settle(close)
                } finally {
                    // The gesture was torn down (recomposed away, cancelled by the system): never stay half way
                    if (!settled) settle(if (opening) !farEnough() else farEnough())
                }
            }
        }
    val dragToClose = sheetDrag(dragNode)
    val dragToOpen = sheetDrag(miniDragNode)
    val goToArtist: (String) -> Unit = { name ->
        closeNowPlaying()
        tab = Tab.LIBRARY
        stacks.getValue(Tab.LIBRARY).add(Screen.Artist(name))
    }
    val goToAlbum: (LibraryTrack) -> Unit = { track ->
        closeNowPlaying()
        tab = Tab.LIBRARY
        stacks.getValue(Tab.LIBRARY).add(Screen.Album(Albums.keyOf(track)))
    }
    /** A playlist's page on the Library stack (View after saving the queue as one). */
    val showPlaylist: (Long) -> Unit = { id ->
        closeNowPlaying()
        tab = Tab.LIBRARY
        stacks.getValue(Tab.LIBRARY).add(Screen.Playlist(id))
    }
    // A Playlist widget was tapped: its playlist's page, once per request
    LaunchedEffect(openPlaylist.first) {
        val stack = stacks.getValue(Tab.LIBRARY)
        if (openPlaylist.first > 0 && stack.lastOrNull() != Screen.Playlist(openPlaylist.second)) showPlaylist(openPlaylist.second)
        else if (openPlaylist.first > 0) { closeNowPlaying(); tab = Tab.LIBRARY }
    }

    val snackbars = remember { SnackbarHostState() }
    val alreadyAdded = stringResource(R.string.msg_folder_already_added)
    val lostOne = stringResource(R.string.msg_folder_lost_access)
    val fix = stringResource(R.string.button_fix)
    val resources = LocalResources.current
    val folderRows by library.folders.collectAsStateWithLifecycle()
    /** Settings > Library, or with [onlyFolder] the folder's own page when there's just one. */
    fun openFolders(onlyFolder: Boolean = false) {
        tab = Tab.SETTINGS
        val settings = stacks.getValue(Tab.SETTINGS)
        while (settings.size > 1) settings.removeAt(settings.lastIndex)
        settings.add(Screen.SettingsLibrary)
        val single = folderRows.singleOrNull()
        if (onlyFolder && single != null) settings.add(Screen.SettingsFolder(single.folder.treeUri))
    }
    // After an update, once: "Updated to x.y.z" with What's new
    val restoredText = stringResource(R.string.msg_restored)
    val restoredPartsText = stringResource(R.string.msg_restored_parts)
    val folderRemovedText = stringResource(R.string.msg_folder_removed)
    val undoText = stringResource(R.string.button_undo)
    val updatedTo = stringResource(R.string.whats_new_updated_snackbar)
    val whatsNew = stringResource(R.string.whats_new_title)
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(Unit) {
        val version = WhatsNew.takeUpdateNotice(appContext) ?: return@LaunchedEffect
        if (snackbars.showSnackbar(updatedTo.format(version), actionLabel = whatsNew, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
            closeNowPlaying()
            tab = Tab.SETTINGS
            val settings = stacks.getValue(Tab.SETTINGS)
            while (settings.size > 1) settings.removeAt(settings.lastIndex)
            settings.add(Screen.SettingsAbout)
            settings.add(Screen.SettingsWhatsNew)
        }
    }
    // Tracks the service couldn't play: it skipped them (or stopped at the last one); a newer one replaces the shown one
    val problemTexts = PlaybackProblem.Kind.entries.associateWith { stringResource(it.message()) }
    val noDecoderUnknown = stringResource(R.string.error_play_no_decoder_unknown)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(playerModel, lifecycle) {
        // Only while the app is on screen: one collected in the background would show when the app came back
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            playerModel.player.problems.collectLatest { problem ->
                val title = problem.title.orEmpty().htmlEncode()
                val template = if (problem.kind == PlaybackProblem.Kind.NO_DECODER && problem.format == null) noDecoderUnknown else problemTexts.getValue(problem.kind)
                val text = AnnotatedString.fromHtml(if (problem.kind == PlaybackProblem.Kind.NO_DECODER) template.format(title, problem.format) else template.format(title)).text
                snackbars.showSnackbar(text, duration = SnackbarDuration.Short)
            }
        }
    }
    LibraryMessages(library) { message ->
        when (message) {
            is LibraryMessage.AlreadyAdded -> snackbars.showSnackbar(
                AnnotatedString.fromHtml(alreadyAdded.format(message.name.htmlEncode())).text,
            )
            is LibraryMessage.LostAccess -> {
                val text = if (message.names.size == 1) {
                    AnnotatedString.fromHtml(lostOne.format(message.names[0].htmlEncode())).text
                } else {
                    resources.getQuantityString(R.plurals.msg_folders_lost_access, message.names.size, message.names.size)
                }
                if (snackbars.showSnackbar(text, actionLabel = fix, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) openFolders()
            }
        }
    }

    val motion = MaterialTheme.motionScheme
    val spatial: FiniteAnimationSpec<IntOffset> = motion.defaultSpatialSpec()
    val effects: FiniteAnimationSpec<Float> = motion.defaultEffectsSpec()
    val fastEffects: FiniteAnimationSpec<Float> = motion.fastEffectsSpec()
    val shift = with(LocalDensity.current) { 30.dp.roundToPx() }

    val starredState = browse.starred.collectAsStateWithLifecycle()
    val starring = remember(browse) { Starring(starredState) { track, on -> browse.setStarred(track, on) } }
    // The mini player floats over the content: its height is what lists add at their end
    val miniShown = hasQueue && currentTrack != null
    var miniHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val bottomOverlay = if (miniShown) miniHeight else 0.dp
    CompositionLocalProvider(
        LocalAddToPlaylist provides { addRequest = it },
        LocalStarring provides starring,
        LocalBottomOverlay provides bottomOverlay,
        LocalCovered provides playerCovers,
    ) {
    SharedTransitionLayout {
    // Its height is the sheet's: known before now playing was ever shown, for a pull from the mini player
    Box(Modifier.fillMaxSize().onSizeChanged { if (it.height > 0) sheetHeight = it.height }) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            SnackbarHost(snackbars) { data ->
                Snackbar(data, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.padding(horizontal = 12.dp))
            }
        },
        bottomBar = {
            Column {
                // Absent while the current track can't be shown (its folder lost access, SPEC §13)
                // Under now playing: it shows as the sheet goes down and through it as it fades; left out while the sheet
                // is fully open and at rest
                if (miniShown && currentTrack != null && !playerCovers) {
                    // A swipe up pulls now playing out with the finger, a tap opens it
                    Box(Modifier.onSizeChanged { if (it.height > 0) miniHeight = with(density) { it.height.toDp() } }.then(dragToOpen)) {
                        MiniPlayer(
                            track = currentTrack,
                            state = playerState,
                            onPlayPause = playerModel.player::togglePlayPause,
                            onReplay = playerModel.player::playFromStart,
                            onNext = playerModel.player::next,
                            onOpen = { openNowPlaying() },
                        )
                    }
                }
                // A scan's count shows only once it has run for SCAN_BADGE_DELAY_MS: the quick scan at every start passes
                // unseen, a long one (new albums, the first run) still shows how many folders are left
                val scanActive = summary.scanning > 0
                val scanShown by produceState(false, scanActive) {
                    value = false
                    if (scanActive) {
                        delay(SCAN_BADGE_DELAY_MS)
                        value = true
                    }
                }
                ShortNavigationBar {
                    Tab.entries.forEach { item ->
                        val selected = item == tab
                        val label = stringResource(item.label)
                        val scanning = item == Tab.SETTINGS && scanActive && scanShown
                        // A dot while a folder has no access, until it's fixed or removed (SPEC §13); not while a scan runs
                        val attention = item == Tab.SETTINGS && !scanActive && summary.unavailable > 0
                        val scanningDescription = when {
                            scanning -> pluralStringResource(R.plurals.content_description_settings_scanning, summary.scanning, summary.scanning)
                            attention -> stringResource(R.string.content_description_settings_attention)
                            else -> null
                        }
                        ShortNavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (selected) {
                                    // Re-selecting a destination returns to its root; Search also clears its query
                                    while (stack.size > 1) stack.removeAt(stack.lastIndex)
                                    if (item == Tab.SEARCH) search.clear()
                                } else {
                                    tab = item
                                    // Selecting Search puts the cursor in its field
                                    if (item == Tab.SEARCH && stacks.getValue(Tab.SEARCH).size == 1) search.requestFocus()
                                }
                            },
                            icon = {
                                BadgedBox(badge = { if (scanning) Badge { Text(formatCount(summary.scanning)) } else if (attention) Badge() }) {
                                    Icon(painterResource(if (selected) item.selectedIcon else item.icon), contentDescription = null)
                                }
                            },
                            label = { Text(label, maxLines = 1) },
                            modifier = if (scanningDescription != null) Modifier.semantics { contentDescription = scanningDescription } else Modifier,
                        )
                    }
                }
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = tab,
            // Fade through between destinations
            transitionSpec = { (fadeIn(effects) + scaleIn(initialScale = 0.92f)) togetherWith fadeOut(fastEffects) },
            // The bottom bar's height is padding already given: the keyboard (imePadding in Search)
            // only adds what it covers beyond it, or the screen ends a bar's height above the keyboard
            // Without the mini player's height: the content runs on under it, with no band of background
            modifier = Modifier.fillMaxSize()
                .padding(bottom = (padding.calculateBottomPadding() - bottomOverlay).coerceAtLeast(0.dp))
                .consumeWindowInsets(PaddingValues(bottom = padding.calculateBottomPadding())),
            label = "destination",
        ) { current ->
            val currentStack = stacks.getValue(current)
            val back: () -> Unit = { currentStack.removeAt(currentStack.lastIndex) }
            // Go to artist / album from any track menu opens the page in this destination's stack
            val trackNavigation = TrackNavigation(
                onGoToArtist = { currentStack.add(Screen.Artist(it)) },
                onGoToAlbum = { track -> currentStack.add(Screen.Album(Albums.keyOf(track))) },
            )
            NavDisplay(
                backStack = currentStack,
                onBack = { if (currentStack.size > 1) currentStack.removeAt(currentStack.lastIndex) },
                entryDecorators = listOf(decorators.getValue(current)),
                // Shared axis X between a list and its pages
                transitionSpec = {
                    (slideInHorizontally(spatial) { shift } + fadeIn(effects)) togetherWith
                        (slideOutHorizontally(spatial) { -shift } + fadeOut(fastEffects))
                },
                popTransitionSpec = {
                    (slideInHorizontally(spatial) { -shift } + fadeIn(effects)) togetherWith
                        (slideOutHorizontally(spatial) { shift } + fadeOut(fastEffects))
                },
                predictivePopTransitionSpec = {
                    (slideInHorizontally(spatial) { -shift } + fadeIn(effects)) togetherWith
                        (slideOutHorizontally(spatial) { shift } + fadeOut(fastEffects))
                },
                entryProvider = entryProvider {
                    entry<Screen.Library> {
                        LibraryScreen(
                            browse,
                            summary = summary,
                            navigation = trackNavigation,
                            onOpenAlbum = { currentStack.add(Screen.Album(it)) },
                            // "No artist" (an empty name) opens its tracks, as an artist's Show all does
                            onOpenArtist = { currentStack.add(if (it == Artists.NONE) Screen.ArtistTracks(it) else Screen.Artist(it)) },
                            onOpenGenre = { currentStack.add(Screen.Genre(it)) },
                            onFolderPicked = { library.onFolderPicked(it) },
                            onSeeSkippedFiles = { openFolders(onlyFolder = true) },
                            snackbars = snackbars,
                            messageScope = scope,
                            onOpenPlaylist = { currentStack.add(Screen.Playlist(it)) },
                        )
                    }
                    entry<Screen.Album> { key ->
                        AlbumScreen(
                            browse,
                            key.key,
                            navigation = trackNavigation,
                            onBack = back,
                            onOpenArtist = { currentStack.add(Screen.Artist(it)) },
                        )
                    }
                    entry<Screen.Artist> { key ->
                        ArtistScreen(
                            browse,
                            key.name,
                            navigation = trackNavigation,
                            onBack = back,
                            onOpenAlbum = { currentStack.add(Screen.Album(it)) },
                            onOpenList = { kind -> currentStack.add(Screen.ArtistList(key.name, kind.name)) },
                        )
                    }
                    entry<Screen.Playlist> { key ->
                        PlaylistScreen(browse, key.id, trackNavigation, snackbars, scope, onBack = back)
                    }
                    entry<Screen.ArtistList> { key ->
                        ArtistListScreen(
                            browse,
                            key.name,
                            ArtistList.entries.firstOrNull { it.name == key.kind } ?: ArtistList.MOST_PLAYED,
                            trackNavigation,
                            onBack = back,
                            onOpenAlbum = { currentStack.add(Screen.Album(it)) },
                        )
                    }
                    entry<Screen.ArtistTracks> { key ->
                        ArtistTracksScreen(browse, key.name, trackNavigation, onBack = back)
                    }
                    entry<Screen.Genre> { key ->
                        GenreScreen(
                            browse,
                            key.key,
                            navigation = trackNavigation,
                            onBack = back,
                            onOpenAlbum = { currentStack.add(Screen.Album(it)) },
                        )
                    }
                    entry<Screen.Search> {
                        SearchScreen(
                            search,
                            browse,
                            navigation = trackNavigation,
                            onOpenAlbum = { currentStack.add(Screen.Album(it)) },
                            onOpenArtist = { currentStack.add(Screen.Artist(it)) },
                            // Pushed on the Search stack (§11)
                            onOpenPlaylist = { currentStack.add(Screen.Playlist(it)) },
                            snackbars = snackbars,
                            messageScope = scope,
                        )
                    }
                    entry<Screen.Settings> {
                        SettingsRootScreen(
                            library,
                            onOpenLibrary = { currentStack.add(Screen.SettingsLibrary) },
                            onOpenViews = { currentStack.add(Screen.SettingsLibraryViews) },
                            onOpenPlayback = { currentStack.add(Screen.SettingsPlayback) },
                            onOpenEqualizer = { currentStack.add(Screen.SettingsEqualizer) },
                            onOpenOutput = { currentStack.add(Screen.SettingsOutput) },
                            onOpenAppearance = { currentStack.add(Screen.SettingsAppearance) },
                            onOpenDisplayBehavior = { currentStack.add(Screen.SettingsDisplayBehavior) },
                            onOpenLyrics = { currentStack.add(Screen.SettingsLyrics) },
                            onOpenLanguage = { currentStack.add(Screen.SettingsLanguage) },
                            onOpenBackup = { currentStack.add(Screen.SettingsBackup) },
                            onOpenReset = { currentStack.add(Screen.SettingsReset) },
                            onOpenAbout = { currentStack.add(Screen.SettingsAbout) },
                        )
                    }
                    entry<Screen.SettingsLibrary> {
                        LibrarySettingsScreen(
                            library,
                            onBack = { currentStack.removeAt(currentStack.lastIndex) },
                            onOpenFolder = { currentStack.add(Screen.SettingsFolder(it)) },
                        )
                    }
                    entry<Screen.SettingsFolder> { key ->
                        FolderScreen(library, key.treeUri, onBack = { currentStack.removeAt(currentStack.lastIndex) }, onRemove = { name ->
                            // Hidden at once; gone for good when the snackbar goes without Undo
                            val uri = key.treeUri
                            library.startRemovingFolder(uri)
                            scope.launch {
                                var undone = false
                                try {
                                    snackbars.currentSnackbarData?.dismiss()
                                    val text = AnnotatedString.fromHtml(folderRemovedText.format(name.htmlEncode())).text
                                    undone = snackbars.showSnackbar(text, actionLabel = undoText, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed
                                } finally {
                                    // Also when the screen goes meanwhile: what was asked for happens
                                    if (undone) library.undoRemovingFolder(uri) else library.finishRemovingFolder(uri)
                                }
                            }
                        })
                    }
                    entry<Screen.SettingsPlayback> { PlaybackSettingsScreen(onBack = back) }
                    entry<Screen.SettingsOutput> { OutputScreen(onBack = back, onOpenDevice = { currentStack.add(Screen.SettingsDevice(it)) }) }
                    entry<Screen.SettingsDevice> { key ->
                        DeviceScreen(
                            key.key,
                            onBack = back,
                            onOpenEqualizer = { currentStack.add(Screen.SettingsDeviceEqualizer) },
                            onOpenCrossfeed = { currentStack.add(Screen.SettingsDeviceCrossfeed(key.key)) },
                            onOpenPreset = { currentStack.add(Screen.SettingsDevicePreset(key.key)) },
                            snackbars = snackbars,
                            messageScope = scope,
                        )
                    }
                    entry<Screen.SettingsEqualizer> { EqualizerScreen(onBack = back, snackbars = snackbars, messageScope = scope) }
                    entry<Screen.SettingsDeviceCrossfeed> { key -> CrossfeedScreen(key.key, onBack = back) }
                    entry<Screen.SettingsDevicePreset> { key -> DevicePresetScreen(key.key, onBack = back) }
                    entry<Screen.SettingsDeviceEqualizer> { EqualizerScreen(onBack = back, snackbars = snackbars, messageScope = scope, appliesTo = false) }
                    entry<Screen.SettingsAbout> {
                        AboutScreen(
                            onBack = back,
                            onOpenWhatsNew = { currentStack.add(Screen.SettingsWhatsNew) },
                            onOpenLicense = { currentStack.add(Screen.SettingsLicense) },
                            onOpenLicenses = { currentStack.add(Screen.SettingsLicenses) },
                        )
                    }
                    entry<Screen.SettingsLicenses> { LicensesScreen(onBack = back) }
                    entry<Screen.SettingsLanguage> { LanguageScreen(onBack = back) }
                    entry<Screen.SettingsAppearance> { AppearanceScreen(onBack = back) }
                    entry<Screen.SettingsDisplayBehavior> { DisplayBehaviorScreen(onBack = back) }
                    entry<Screen.SettingsLyrics> { LyricsSettingsScreen(onBack = back) }
                    entry<Screen.SettingsReset> { ResetScreen(onBack = back, snackbars = snackbars, messageScope = scope) }
                    entry<Screen.SettingsBackup> {
                        BackupScreen(onBack = back, snackbars = snackbars, messageScope = scope, onRestored = { parts, count ->
                            // Library > Playlists, with the result (SPEC-settings-v2 §7.3 step 5); without the
                            // playlists the page stays
                            if (parts.playlists) {
                                closeNowPlaying()
                                tab = Tab.LIBRARY
                                val libraryStack = stacks.getValue(Tab.LIBRARY)
                                while (libraryStack.size > 1) libraryStack.removeAt(libraryStack.lastIndex)
                                browse.showView(LibraryView.PLAYLISTS)
                            }
                            scope.launch {
                                snackbars.currentSnackbarData?.dismiss()
                                snackbars.showSnackbar(if (parts.settings && parts.playlists) restoredText.format(count) else restoredPartsText, duration = SnackbarDuration.Short)
                            }
                        })
                    }
                    entry<Screen.SettingsWhatsNew> { WhatsNewScreen(onBack = back) }
                    entry<Screen.SettingsLicense> { AppLicenseScreen(onBack = back) }
                    entry<Screen.SettingsLibraryViews> { LibraryViewsScreen(browse, onBack = back) }
                },
            )
        }
    }
    // Tint the system bars off: the app's bars reach behind the status bar and the navigation bar, so the background is
    // laid over them there, under now playing, which has it anyway
    if (!tintSystemBars) {
        val background = MaterialTheme.colorScheme.surface
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(background))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars).background(background))
    }
    // Now playing over everything, without navigation bar and mini player (SPEC §3.3)
    if (playerShown) {
        // Registered here, after the destinations, so they win over the pages' own Back while open
        BackHandler(enabled = detailsOpen) { detailsOpen = false }
        BackHandler(enabled = equalizerOpen) { equalizerOpen = false }
        // Before the settings' handler: a device's page opened from the output details lies over them and wins
        BackHandler(enabled = outputOpen && !equalizerOpen && settingsOpen == null) { outputOpen = false }
        // A device's page goes back where it was opened from: the Devices page, or now playing from the output details
        fun leaveSettings() {
            val open = settingsOpen
            settingsOpen = when {
                open?.startsWith(CROSSFEED_PAGE) == true -> if (crossfeedFromDevice) DEVICE_PAGE + open.removePrefix(CROSSFEED_PAGE) else null
                // Only opened from a device's page
                open?.startsWith(PRESET_PAGE) == true -> DEVICE_PAGE + open.removePrefix(PRESET_PAGE)
                open?.startsWith(DEVICE_PAGE) == true && !deviceFromPlayer -> "output"
                // Opened from the Level meter's tiles: back to the meter, which measures afresh
                open == LEVEL_EQUALIZER || open == LEVEL_REPLAYGAIN -> LEVEL_PAGE
                else -> null
            }
        }
        BackHandler(enabled = settingsOpen != null) { leaveSettings() }
        PredictiveBackHandler(enabled = playerOpen && !detailsOpen && !equalizerOpen && settingsOpen == null && !outputOpen) { events ->
            try {
                events.collect { sheet.snapTo(it.progress) }
            } catch (canceled: CancellationException) {
                // The gesture was cancelled: back to fully open
                glide(true)
                throw canceled
            }
            // Closing disables this handler, which cancels its coroutine: run outside it
            glide(false)
        }
        // Moved down and faded as a layer only (no new layout), by the sheet's position
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { sheetHeight = it.height }
                .graphicsLayer {
                    translationY = sheet.value * size.height
                    alpha = sheetAlpha(sheet.value)
                },
        ) {
            NowPlayingScreen(
                track = currentTrack,
                details = currentDetails,
                gain = currentGain,
                state = playerState,
                player = playerModel.player,
                dragArea = dragToClose,
                onClose = { closeNowPlaying() },
                onGoToArtist = goToArtist,
                onGoToAlbum = goToAlbum,
                onDetails = { detailsOpen = true },
                onQueue = { queueOpen = true },
                onOutputSettings = { settingsOpen = "output" },
                onOutput = { outputOpen = true },
            )
            if (queueOpen) {
                // Over now playing, so not covered by it: its bars move
                CompositionLocalProvider(LocalCovered provides false) {
                    QueueSheet(
                        queue, playerState.shuffle, playerState.repeatMode, playerState.isPlaying, tracksByUri, playerModel.player,
                        onDismiss = { queueOpen = false },
                        // The sheet closes, so the result's snackbar (with View) can be seen
                        onSaveAsPlaylist = { queueOpen = false; queueToSave = it },
                    )
                }
            }
            AnimatedVisibility(
                visible = detailsOpen,
                enter = slideInHorizontally(spatial) { shift } + fadeIn(effects),
                exit = slideOutHorizontally(spatial) { shift } + fadeOut(fastEffects),
            ) {
                TrackDetailsScreen(playerModel, onBack = { detailsOpen = false })
            }
            // Under the equaliser's and the settings' pages: Playback, the equaliser and a USB device's page open over
            // it
            AnimatedVisibility(
                visible = outputOpen,
                enter = slideInHorizontally(spatial) { shift } + fadeIn(effects),
                exit = slideOutHorizontally(spatial) { shift } + fadeOut(fastEffects),
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        CompositionLocalProvider(LocalBottomOverlay provides 0.dp) {
                            OutputPathScreen(
                                details = currentDetails,
                                gain = currentGain,
                                onBack = { outputOpen = false },
                                onOpenDevice = { key -> deviceFromPlayer = true; settingsOpen = DEVICE_PAGE + key },
                                // Both open over this page, so Back returns to it
                                onOpenPlayback = { settingsOpen = "playback" },
                                onOpenDsd = { settingsOpen = PLAYBACK_AT_DSD },
                                onOpenEqualizer = { equalizerForDevice = false; equalizerOpen = true },
                                onOpenCrossfeed = { key -> crossfeedFromDevice = false; settingsOpen = CROSSFEED_PAGE + key },
                                onOpenLevel = { asFile -> settingsOpen = LEVEL_PAGE + if (asFile) LEVEL_AS_FILE else "" },
                                onOpenFile = { dop -> settingsOpen = FILE_PAGE + if (dop) FILE_AS_DOP else "" },
                                onOpenVolume = { settingsOpen = VOLUME_PAGE },
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = equalizerOpen,
                enter = slideInHorizontally(spatial) { shift } + fadeIn(effects),
                exit = slideOutHorizontally(spatial) { shift } + fadeOut(fastEffects),
            ) {
                // A Surface for the content colour as well as the background; no mini player to keep clear of here
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        CompositionLocalProvider(LocalBottomOverlay provides 0.dp) {
                            EqualizerScreen(onBack = { equalizerOpen = false }, snackbars = snackbars, messageScope = scope, topInsets = false, appliesTo = !equalizerForDevice)
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = settingsOpen != null,
                enter = slideInHorizontally(spatial) { shift } + fadeIn(effects),
                exit = slideOutHorizontally(spatial) { shift } + fadeOut(fastEffects),
            ) {
                // The page stays what it was while it slides out
                var page by remember { mutableStateOf(settingsOpen) }
                settingsOpen?.let { page = it }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        CompositionLocalProvider(LocalBottomOverlay provides 0.dp) {
                            val shown = page
                            if (shown == "output") OutputScreen(onBack = { settingsOpen = null }, onOpenDevice = { deviceFromPlayer = false; settingsOpen = DEVICE_PAGE + it }, topInsets = false)
                            else if (shown != null && shown.startsWith(DEVICE_PAGE)) DeviceScreen(
                                shown.removePrefix(DEVICE_PAGE),
                                onBack = { leaveSettings() },
                                // The equaliser's page lies under this one; from the output page, whose Equalizer step
                                // leads there, none
                                onOpenEqualizer = if (deviceFromPlayer) null else ({ settingsOpen = null; equalizerForDevice = true; equalizerOpen = true }),
                                onOpenCrossfeed = { crossfeedFromDevice = true; settingsOpen = CROSSFEED_PAGE + shown.removePrefix(DEVICE_PAGE) },
                                onOpenPreset = { settingsOpen = PRESET_PAGE + shown.removePrefix(DEVICE_PAGE) },
                                snackbars = snackbars,
                                messageScope = scope,
                                topInsets = false,
                            )
                            else if (shown != null && shown.startsWith(CROSSFEED_PAGE)) CrossfeedScreen(shown.removePrefix(CROSSFEED_PAGE), onBack = { leaveSettings() }, topInsets = false)
                            else if (shown != null && shown.startsWith(PRESET_PAGE)) DevicePresetScreen(shown.removePrefix(PRESET_PAGE), onBack = { leaveSettings() }, topInsets = false)
                            else if (shown != null && shown.startsWith(LEVEL_PAGE)) LevelScreen(
                                asFile = shown == LEVEL_PAGE + LEVEL_AS_FILE,
                                onBack = { leaveSettings() },
                                onOpenEqualizer = { settingsOpen = LEVEL_EQUALIZER },
                                onOpenReplayGain = { settingsOpen = LEVEL_REPLAYGAIN },
                                topInsets = false,
                            )
                            // The equaliser as from the output page's step, but over the Level meter, so Back returns
                            // there
                            else if (shown == LEVEL_EQUALIZER) EqualizerScreen(onBack = { leaveSettings() }, snackbars = snackbars, messageScope = scope, topInsets = false, atPreamp = true)
                            else if (shown != null && shown.startsWith(FILE_PAGE)) FileScreen(playerModel, dop = shown == FILE_PAGE + FILE_AS_DOP, onBack = { leaveSettings() }, topInsets = false)
                            else if (shown == VOLUME_PAGE) VolumeScreen(onBack = { leaveSettings() }, topInsets = false)
                            else PlaybackSettingsScreen(onBack = { leaveSettings() }, topInsets = false, atDsd = shown == PLAYBACK_AT_DSD)
                        }
                    }
                }
            }
            // Snackbars started here (Add to playlist) would show under this overlay otherwise
            SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) { data ->
                Snackbar(data, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.padding(horizontal = 12.dp))
            }
        }
    }
    }
    }
    PlaylistActionsHost(
        viewModel = browse,
        snackbars = snackbars,
        scope = scope,
        addRequest = addRequest,
        onAddDone = { addRequest = null },
        queueToSave = queueToSave,
        onSaveDone = { queueToSave = null },
        onOpenPlaylist = { id -> showPlaylist(id) },
    )
    }
}

/** How long a scan runs before the Settings button shows its count. */
private const val SCAN_BADGE_DELAY_MS = 1500L

/** The glides of now playing: opening, closing, and back to open after a drag that didn't close it. */
private const val OPEN_MS = 400
private const val CLOSE_MS = 450
private const val BACK_MS = 350

/** How far now playing must be down when the finger lets go for it to close, without a flick. */
private val CLOSE_DISTANCE = 120.dp

/**
 * The transparency of now playing by how far down it is (0 open, 1 closed), not by time: fully opaque until
 * [OPAQUE_UNTIL] of the way, then a soft fade to nothing at the end. The same on the way up when it opens.
 */
private const val OPAQUE_UNTIL = 0.35f

private fun sheetAlpha(down: Float): Float {
    val x = ((down - OPAQUE_UNTIL) / (1f - OPAQUE_UNTIL)).coerceIn(0f, 1f)
    return 1f - x * x * (3f - 2f * x)
}

/** How long a request to open now playing waits for the queue to be there. */
private const val OPEN_WAIT_MS = 5_000L

/** Before a device's key in the name of a settings page shown over now playing. */
private const val DEVICE_PAGE = "device:"
private const val CROSSFEED_PAGE = "crossfeed:"
// The Level meter page over the output details; with LEVEL_AS_FILE when bit-perfect (the file's own level)
private const val LEVEL_PAGE = "level:"
// A device's equaliser preset, from its page
private const val PRESET_PAGE = "preset:"
private const val LEVEL_AS_FILE = "file"
// The File page over the output details, from its File step; with FILE_AS_DOP when a DSD file goes on as DoP
private const val FILE_PAGE = "file:"
private const val FILE_AS_DOP = "dop"
// The System volume page over the output details, from its System volume step
private const val VOLUME_PAGE = "volume"

/** Settings > Playback over now playing, opened at its DSD group (the output page's DSD step). */
private const val PLAYBACK_AT_DSD = "playback:dsd"

/** From the Level meter's tiles: the equaliser at its pre-amp, Settings > Playback with its ReplayGain group on top. */
private const val LEVEL_EQUALIZER = "level-equalizer"
private const val LEVEL_REPLAYGAIN = "playback:signal"

/** The snackbar's sentence for each kind of failed track (the title in bold; NO_DECODER also names the format). */
private fun PlaybackProblem.Kind.message(): Int = when (this) {
    PlaybackProblem.Kind.NO_DECODER -> R.string.error_play_no_decoder
    PlaybackProblem.Kind.MISSING -> R.string.error_play_missing
    PlaybackProblem.Kind.NO_ACCESS -> R.string.error_play_no_access
    PlaybackProblem.Kind.DAMAGED -> R.string.error_play_damaged
    PlaybackProblem.Kind.OUTPUT -> R.string.error_play_output
    PlaybackProblem.Kind.INVALID_AUDIO -> R.string.error_play_invalid_audio
    PlaybackProblem.Kind.FAILED -> R.string.error_play_failed
    PlaybackProblem.Kind.NOTHING_PLAYS -> R.string.error_play_nothing
}

/**
 * How closely the now playing sheet follows the finger, up and down, at each step of Settings > Interface and behavior
 * >
 * Now playing swipe (1 soft … 5 exact): [resistance] the share of the finger's way it moves (below 1 a little slower than the
 * finger), [seconds] how quickly it catches up (the time in which it covers about two thirds of the way left). Never
 * quite 0 at Exact: the small smoothing keeps a shaking hand from shaking the sheet
 */
private class SheetFollow(val resistance: Float, val seconds: Float) {
    companion object {
        private val steps = listOf(
            SheetFollow(0.85f, 0.040f),
            SheetFollow(0.89f, 0.034f),
            SheetFollow(0.93f, 0.028f),
            SheetFollow(0.96f, 0.021f),
            SheetFollow(1.00f, 0.015f),
        )

        fun of(step: Int): SheetFollow = steps[(step.coerceIn(SHEET_FOLLOW_STEPS) - 1)]
    }
}

/** The glide after letting go: quick start, long soft end. */
private val SETTLE_EASING = CubicBezierEasing(0.2f, 0f, 0f, 1f)
