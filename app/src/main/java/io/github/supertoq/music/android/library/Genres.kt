package io.github.supertoq.music.android.library

import java.text.Collator
import java.util.Locale
import io.github.supertoq.music.android.data.LibraryTrack

/**
 * A genre as the Genres view and its page show it (owner's request, 21.12.2026): every track tagged with it, whatever
 * else it is tagged with, and the albums those tracks are on. An album with tracks of several genres is under each of
 * them. Names equal but for case or spaces are one genre, as artists are; a tag isn't split ("Rock; Pop" is one
 * genre), as an artist tag isn't either.
 *
 * @param key [Genres.key] of the name; [Genres.NONE] for the tracks without a genre
 * @param name As first found; empty for [Genres.NONE], which the UI names "No genre"
 * @param albums The albums with at least one of its tracks, newest first
 * @param tracks All of its tracks
 */
data class Genre(
    val key: String,
    val name: String,
    val albums: List<Album>,
    val tracks: List<LibraryTrack>,
) {
    val isNone: Boolean get() = key == Genres.NONE

    /** For the mixed cover: the newest albums' covers, up to four; a track's own when it is on no album. */
    val coverTracks: List<LibraryTrack>
        get() = albums.mapNotNull { it.coverTrack }.take(MIXED_COVERS).ifEmpty { listOfNotNull(tracks.firstOrNull { it.hasCover }) }

    /** Its tracks on no album (no album tag), by title: on the genre's page under the albums. */
    val looseTracks: List<LibraryTrack> by lazy {
        val onAlbums = albums.flatMapTo(HashSet()) { album -> album.tracks.map { it.documentUri } }
        tracks.filter { it.documentUri !in onAlbums }.sortedBy { it.displayTitle.lowercase() }
    }

    /** This genre's tracks on [album], in the album's order. */
    fun tracksOn(album: Album): List<LibraryTrack> {
        val own = tracks.mapTo(HashSet()) { it.documentUri }
        return album.tracks.filter { it.documentUri in own }
    }

    /** Play order: the albums newest first, each with only this genre's tracks, then the tracks on no album. */
    fun playOrder(): List<LibraryTrack> {
        val own = tracks.mapTo(HashSet()) { it.documentUri }
        return albums.flatMap { album -> album.tracks.filter { it.documentUri in own } } + looseTracks
    }

    companion object {
        /** The most covers the mixed cover shows (two by two). */
        const val MIXED_COVERS = 4
    }
}

object Genres {
    /** The key of the tracks without a genre: no name can have it, an empty tag is never stored. */
    const val NONE = ""

    fun key(name: String): String = name.trim().lowercase(Locale.ROOT)

    private val newestFirst = compareBy<Album, Int?>(nullsLast(reverseOrder())) { it.year }.thenByDescending { it.addedAt }

    fun build(tracks: List<LibraryTrack>, albums: List<Album>): List<Genre> {
        val albumOf = HashMap<String, Album>()
        albums.forEach { album -> album.tracks.forEach { albumOf[it.documentUri] = album } }
        val names = HashMap<String, String>()
        val byGenre = HashMap<String, MutableList<LibraryTrack>>()
        for (track in tracks) {
            // Names equal but for case or spaces are one genre: the track once
            val keys = track.genres.mapNotNull { name ->
                key(name).takeIf { it.isNotEmpty() }?.also { names.putIfAbsent(it, name.trim()) }
            }.distinct()
            if (keys.isEmpty()) byGenre.getOrPut(NONE) { mutableListOf() } += track
            else keys.forEach { byGenre.getOrPut(it) { mutableListOf() } += track }
        }
        return byGenre.map { (k, members) ->
            val onAlbums = members.mapNotNull { albumOf[it.documentUri] }.distinctBy { it.key }.sortedWith(newestFirst)
            Genre(k, names[k].orEmpty(), onAlbums, members)
        }
    }

    /** By name, as the Artists view sorts; the tracks without a genre last, under [Sections.OTHER]. */
    fun sort(genres: List<Genre>, locale: Locale): Sorted<Genre> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }
        val (none, named) = genres.partition { it.isNone }
        val sorted = named.map { it to collator.getCollationKey(it.name) }.sortedBy { it.second }.map { it.first } + none
        return Sorted(sorted, sorted.map { if (it.isNone) Sections.OTHER else Sections.letter(it.name, locale) })
    }
}
