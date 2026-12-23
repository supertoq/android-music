package io.github.supertoq.music.android.library

import android.content.ContentResolver
import android.content.SharedPreferences
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.core.content.edit
import androidx.core.net.toUri
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import io.github.supertoq.music.android.data.FileState
import io.github.supertoq.music.android.data.FolderCover
import io.github.supertoq.music.android.data.LibraryFolder
import io.github.supertoq.music.android.data.LibraryFolderDao
import io.github.supertoq.music.android.data.LibraryFolders
import io.github.supertoq.music.android.data.ScannedFile
import io.github.supertoq.music.android.data.SkipReason
import io.github.supertoq.music.android.data.SkippedFile
import io.github.supertoq.music.android.data.Track
import io.github.supertoq.music.android.data.TrackDao
import io.github.supertoq.music.android.playback.PlatformDecoders
import io.github.supertoq.music.android.tags.AudioCodec
import io.github.supertoq.music.android.tags.FileChannelSource
import io.github.supertoq.music.android.tags.TagParser

/** A folder in a running scan: [total] is known once its files have been listed. */
data class FolderScan(val listing: Boolean = true, val done: Int = 0, val total: Int = 0)

/**
 * Incremental scan of the picked folders, one after another: list a folder, read tags only of
 * files that are new or changed (size or modification time), drop files that are gone. Results
 * are written in batches, so a scan cut short keeps what it had read and the next one continues.
 */
class LibraryScanner(
    private val resolver: ContentResolver,
    private val folders: LibraryFolderDao,
    private val tracks: TrackDao,
    private val scope: CoroutineScope,
    /** Where the last scan's end is kept (not a setting: Restore defaults leaves it). */
    private val stamps: SharedPreferences,
) {
    /** Folders waiting in or going through the running scan, by tree URI. Empty when idle. */
    private val _progress = MutableStateFlow<Map<String, FolderScan>>(emptyMap())
    val progress: StateFlow<Map<String, FolderScan>> = _progress.asStateFlow()

    /** Folders the app can't read (no grant, volume missing); their tracks are kept. */
    private val _unavailable = MutableStateFlow<Set<String>>(emptySet())
    val unavailable: StateFlow<Set<String>> = _unavailable.asStateFlow()

    /** Formats this phone has no decoder for, as of this scan's start (checkDecoders). */
    @Volatile private var missingDecoders = emptySet<AudioCodec>()

    /** Indexed tracks in a format that just lost its decoder: this scan reads them again (checkDecoders). */
    private var recheck = emptySet<String>()

    /** The missing decoders' stamp to keep once this scan has listed every folder; null when nothing changed. */
    private var pendingStamp: String? = null

    /** Folders whose last listing failed although the grant was there (e.g. an SD card taken out). */
    private var listingFailed = emptySet<String>()

    private val _lastScan = MutableStateFlow(stamps.getLong(LAST_SCAN, 0L).takeIf { it > 0 })

    /** When the last scan of all folders ended (Settings > Music folders > Scan now); null before the first. */
    val lastScan: StateFlow<Long?> = _lastScan.asStateFlow()

    private val _lastManualScan = MutableStateFlow<Long?>(null)

    /**
     * When the last scan asked for in Settings (Scan now) ended in this run; null before one. Artist pictures are looked
     * for again after it, not after the scan at each start.
     */
    val lastManualScan: StateFlow<Long?> = _lastManualScan.asStateFlow()

    private val mutex = Mutex()
    private var rescanRequested = false
    private var manualRequested = false
    private var job: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private val parsing = Dispatchers.IO.limitedParallelism(PARALLEL_READS)

    /**
     * The scan when the app opens (MainActivity). Skipped, with only the folders' access checked ([refreshAccess]), when
     * Manual scan only is on ([enabled] false, owner's request 22.12.2026: then Scan now decides) or the last scan reached
     * every folder less than [START_SCAN_GAP_MS] ago (the app closed and opened again).
     */
    fun requestStartScan(enabled: Boolean) {
        val last = _lastScan.value
        val now = System.currentTimeMillis()
        val recent = last != null && now - last in 0 until START_SCAN_GAP_MS && !stamps.getBoolean(LAST_SCAN_INCOMPLETE, false)
        if (enabled && !recent) {
            requestScan()
            return
        }
        Log.i(TAG, if (enabled) "Start scan skipped: the last one ended ${(now - (last ?: now)) / 1000} s ago" else "Manual scan only is on, no scan at start")
        scope.launch { refreshAccess() }
    }

    /** Starts a scan of all folders; a request during a scan runs one more scan after it. [manual]: Scan now. */
    fun requestScan(manual: Boolean = false) {
        synchronized(this) {
            rescanRequested = true
            if (manual) manualRequested = true
            if (job?.isActive == true) return
            job = scope.launch {
                while (takeRequest()) {
                    val asked = synchronized(this@LibraryScanner) { manualRequested.also { manualRequested = false } }
                    mutex.withLock { scanAll() }
                    if (asked) _lastManualScan.value = System.currentTimeMillis()
                }
            }
        }
    }

    private fun takeRequest(): Boolean = synchronized(this) {
        rescanRequested.also { rescanRequested = false }
    }

    /** Re-checks the grants without listing anything, e.g. when the folders page is shown. */
    suspend fun refreshAccess() = withContext(Dispatchers.IO) {
        val all = folders.all().map { it.treeUri }
        listingFailed = listingFailed intersect all.toSet()
        _unavailable.value = all.filterTo(HashSet()) { !LibraryFolders.isGranted(resolver, it) } + listingFailed
    }

    private suspend fun scanAll() = withContext(Dispatchers.IO) {
        val started = SystemClock.elapsedRealtime()
        // Unfinished until it ends: a scan cut short (the app closed meanwhile) is run again at the next start
        stamps.edit { putBoolean(LAST_SCAN_INCOMPLETE, true) }
        val all = folders.all()
        _progress.value = all.associate { it.treeUri to FolderScan() }
        val failed = mutableSetOf<String>()
        try {
            // A parser that reads more formats than the one that last scanned: files skipped as
            // unsupported are forgotten, so this scan reads them again (unchanged skipped files aren't)
            if (stamps.getInt(PARSER_VERSION, 1) < CURRENT_PARSER) {
                tracks.forgetUnsupported()
                stamps.edit { putInt(PARSER_VERSION, CURRENT_PARSER) }
            }
            checkDecoders()
            for (folder in all) {
                if (!scanFolder(folder, all)) failed += folder.treeUri
                _progress.update { it - folder.treeUri }
            }
            if (failed.isEmpty()) pendingStamp?.let { stamp -> stamps.edit { putString(MISSING_DECODERS, stamp) } }
            // Only a scan of something: no stamp means no folder was ever scanned (the first run)
            if (all.isNotEmpty()) {
                val now = System.currentTimeMillis()
                // Ended; whether a folder couldn't be listed: then the next start scans again, however soon
                stamps.edit {
                    putLong(LAST_SCAN, now)
                    putBoolean(LAST_SCAN_INCOMPLETE, failed.isNotEmpty())
                }
                _lastScan.value = now
            }
            // How long a scan takes, to compare (adb logcat -s LibraryScanner)
            Log.i(TAG, "Scan of ${all.size} folders took ${SystemClock.elapsedRealtime() - started} ms, ${failed.size} not reached")
        } finally {
            _progress.value = emptyMap()
            listingFailed = failed.filterTo(HashSet()) { LibraryFolders.isGranted(resolver, it) }
            _unavailable.value = failed
        }
    }

    /**
     * Formats this phone can't decode (PlatformDecoders): when that set differs from the stamp (the first scan with
     * this check, a system update), files skipped for want of a decoder and tracks the index has in a format now
     * without one are read again ([recheck]) – read, not moved by what is stored, so the current parser decides, and
     * only in the folders this scan lists: a folder that can't be listed keeps its tracks and skipped files as they
     * are. [read] skips with [missingDecoders]. The stamp is written only after a scan that listed every folder
     * ([pendingStamp]), so such a folder gets its turn next time.
     */
    private suspend fun checkDecoders() {
        recheck = emptySet()
        pendingStamp = null
        val before = stamps.getString(MISSING_DECODERS, null)
        // A codec list that can't be read, or lacks the MP3 decoder every Android device has (a broken vendor build), is no
        // answer: the last stamped one stays, and the library as it is
        val types = runCatching { PlatformDecoders.phoneDecoderTypes() }.getOrNull()?.takeIf { PlatformDecoders.isPlausible(it) }
        if (types == null) {
            missingDecoders = before.orEmpty().split(',').mapNotNullTo(HashSet()) { name -> AudioCodec.entries.firstOrNull { it.name == name } }
            return
        }
        val missing = PlatformDecoders.missing(types)
        missingDecoders = missing
        val names = missing.map { it.name }.sorted()
        val stamp = names.joinToString(",")
        if (before == stamp) return
        pendingStamp = stamp
        recheck = (tracks.urisSkippedForDecoder() + if (names.isEmpty()) emptyList() else tracks.urisOfCodecs(names)).toHashSet()
    }

    /** False when the folder couldn't be listed; its tracks stay as they were. */
    private suspend fun scanFolder(folder: LibraryFolder, all: List<LibraryFolder>): Boolean {
        val uri = folder.treeUri
        if (!LibraryFolders.isGranted(resolver, uri)) return false
        val (authority, _) = LibraryFolders.rootOf(uri)
        val nested = all.asSequence()
            .filter { it.treeUri != uri }
            .map { LibraryFolders.rootOf(it.treeUri) }
            .filter { it.first == authority }
            .mapTo(HashSet()) { it.second }
        val listing = try {
            FolderWalker.list(resolver, uri, nested)
        } catch (_: FolderWalker.IncompleteListing) {
            return false
        }
        val files = listing.files
        val images = FolderCovers.byDirectory(listing.images)
        val coverOf = { file: ScannedFile -> FolderCovers.forTrack(file.relativePath, images)?.let(FolderCover::of) }

        val known = (tracks.trackStates(uri) + tracks.skippedStates(uri)).associateBy { it.documentUri }
        val toRead = files.filter { known[it.documentUri]?.matches(it) != true || it.documentUri in recheck }
        val present = files.mapTo(HashSet()) { it.documentUri }
        val gone = known.keys.filter { it !in present }
        if (gone.isNotEmpty()) tracks.removeFiles(gone)
        // A cover image added, replaced or removed beside tracks that didn't change: the tracks read
        // below get theirs with the rest
        val byUri = files.associateBy { it.documentUri }
        val covers = tracks.folderCovers(uri).mapNotNull { stored ->
            val file = byUri[stored.documentUri] ?: return@mapNotNull null
            val cover = coverOf(file)
            if (cover == stored.folderCover) null else stored.documentUri to cover
        }.toMap()
        if (covers.isNotEmpty()) tracks.setFolderCovers(covers)

        _progress.update { it + (uri to FolderScan(listing = false, total = toRead.size)) }
        toRead.chunked(BATCH).forEach { batch ->
            val results = coroutineScope { batch.map { file -> async(parsing) { read(file, coverOf(file)) } }.awaitAll() }
            tracks.applyResults(results.filterIsInstance<Track>(), results.filterIsInstance<SkippedFile>())
            _progress.update { map ->
                val current = map[uri] ?: return@update map
                map + (uri to current.copy(done = current.done + batch.size))
            }
        }
        return true
    }

    private fun FileState.matches(file: ScannedFile) = size == file.size && lastModified == file.lastModified

    /** A [Track], or a [SkippedFile] saying why not. */
    private fun read(file: ScannedFile, folderCover: FolderCover?): Any {
        val parsed = try {
            val descriptor = resolver.openFileDescriptor(file.documentUri.toUri(), "r")
                ?: return SkippedFile.from(file, SkipReason.UNREADABLE)
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { stream ->
                TagParser.parse(FileChannelSource(stream.channel)) // null: not a format we read
            }
        } catch (_: IOException) {
            return SkippedFile.from(file, SkipReason.UNREADABLE)
        } catch (_: SecurityException) {
            return SkippedFile.from(file, SkipReason.UNREADABLE)
        } catch (_: IllegalArgumentException) {
            return SkippedFile.from(file, SkipReason.UNREADABLE)
        }
        return when (parsed?.properties?.codec) {
            null, AudioCodec.UNKNOWN -> SkippedFile.from(file, SkipReason.UNSUPPORTED)
            AudioCodec.PROTECTED -> SkippedFile.from(file, SkipReason.PROTECTED)
            in missingDecoders -> SkippedFile.from(file, SkipReason.NO_DECODER)
            else -> Track.from(file, parsed, folderCover)
        }
    }

    private companion object {
        const val PARALLEL_READS = 4
        private const val TAG = "LibraryScanner"
        private const val LAST_SCAN = "last_scan"

        /**
         * Whether the last scan didn't end or missed a folder (couldn't list it): the next start scans then, however soon
         * it comes.
         */
        private const val LAST_SCAN_INCOMPLETE = "last_scan_incomplete"

        /** A start this soon after a scan that reached every folder doesn't scan again. */
        const val START_SCAN_GAP_MS = 10L * 60 * 1000
        private const val PARSER_VERSION = "parser_version"
        /** The formats the phone lacked a decoder for at the last scan, comma-separated AudioCodec names. */
        private const val MISSING_DECODERS = "missing_decoders"

        /** Raised whenever the parser learns a format: 2 = DSD (DSF, DSDIFF). */
        private const val CURRENT_PARSER = 2
        const val BATCH = 100
    }
}
