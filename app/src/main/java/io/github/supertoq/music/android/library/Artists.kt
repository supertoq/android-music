package io.github.supertoq.music.android.library

import java.text.Collator
import java.util.Locale
import io.github.supertoq.music.android.data.LibraryTrack

/**
 * Everyone who is an album artist or a track artist (SPEC §6.1). "Various artists" is a UI string,
 * never a name, so it doesn't appear; a tag literally reading "Various Artists" does.
 */
data class Artist(
    val key: String,
    val name: String,
    val sortName: String,
    /** Albums under this artist's name, newest first. */
    val ownAlbums: List<Album>,
    /** Other albums with tracks by this artist, newest first. */
    val appearsOn: List<Album>,
    /** All tracks by this artist. */
    val tracks: List<LibraryTrack>,
) {
    /** The newest own album's cover, for the list's avatar. */
    val avatar: LibraryTrack? get() = ownAlbums.firstNotNullOfOrNull { it.coverTrack }

    /** Play order (SPEC §6.2): own albums in track order, then Appears on, then the rest. */
    fun playOrder(): List<LibraryTrack> {
        val ownTracks = ownAlbums.flatMap { it.tracks }
        val appears = appearsOn.flatMap { album -> tracksOn(album) }
        val listed = (ownTracks + appears).mapTo(HashSet()) { it.documentUri }
        return ownTracks + appears + tracks.filter { it.documentUri !in listed }
    }

    /** The tracks without an artist ([Artists.NONE]), shown as "No artist". */
    val isNone: Boolean get() = key == Artists.NONE

    /** The tags that only say "Various artists" as one artist ([Artists.VARIOUS]). */
    val isVarious: Boolean get() = key == Artists.VARIOUS

    /** This artist's tracks on [album], in the album's order. */
    fun tracksOn(album: Album): List<LibraryTrack> = album.tracks.filter { track ->
        track.artists.any { if (isVarious) Albums.namesVarious(it) else Artists.key(it) == key }
    }
}

object Artists {
    fun key(name: String): String = name.trim().lowercase(Locale.ROOT)

    /** The key of the tracks without an artist: no name's key is empty. */
    const val NONE = ""

    /**
     * The key of Various artists as one artist (Settings › Library views › Handling of multiple artists): no tag
     * gives it, as a tag's values never hold a NUL.
     */
    const val VARIOUS = "\u0000various"

    /**
     * The artist a page was opened for by [name]: its own entry, else Various artists for a name that only says so
     * (a track's "VA" from Now playing, or the name in another language once the app's language was changed).
     */
    fun find(byKey: Map<String, Artist>, name: String): Artist? =
        byKey[key(name)] ?: byKey[VARIOUS]?.takeIf { Albums.namesVarious(name) }

    /**
     * Whether [track] has no artist at all, neither its own nor an album artist: then no artist leads to it, and it
     * stands under "No artist" at the end of the Artists view with All artists on.
     */
    fun hasNone(track: LibraryTrack): Boolean = track.artists.all { it.isBlank() } && track.albumArtists.all { it.isBlank() }

    /** "No artist" as an entry of the list: the [tracks] without an artist, nothing else. */
    fun none(tracks: List<LibraryTrack>): Artist = Artist(NONE, "", "", emptyList(), emptyList(), tracks)

    private val newestFirst = compareBy<Album, Int?>(nullsLast(reverseOrder())) { it.year }.thenByDescending { it.addedAt }

    /**
     * With [various] (the name in the app's language), the tags that only say "Various artists"
     * ([Albums.namesVarious]) are one artist of that name: the albums with such an album artist tag are their own,
     * the tracks with such an artist tag theirs. Without it, such an album artist tag names no one and an artist tag
     * is a name like any other.
     */
    fun build(tracks: List<LibraryTrack>, albums: List<Album>, various: String? = null): List<Artist> {
        val names = HashMap<String, String>()
        val sortTags = HashMap<String, String>()
        val own = HashMap<String, MutableList<Album>>()
        val byArtist = HashMap<String, MutableList<LibraryTrack>>()
        val albumOf = HashMap<String, Album>()
        fun keyOf(name: String): String = if (various != null && Albums.namesVarious(name)) VARIOUS else key(name)
        for (album in albums) {
            album.tracks.forEach { albumOf[it.documentUri] = album }
            // An album shown under the one artist all its tracks share is Various artists' when that name only says so
            for (name in album.shownArtists) {
                val k = keyOf(name)
                names.putIfAbsent(k, if (k == VARIOUS) various!! else name.trim())
                own.getOrPut(k) { mutableListOf() } += album
            }
            if (various != null && album.namedVarious) {
                names[VARIOUS] = various
                own.getOrPut(VARIOUS) { mutableListOf() } += album
            }
            if (album.albumArtists.size == 1) album.albumArtistSort?.let { sortTags.putIfAbsent(key(album.albumArtists[0]), it) }
        }
        for (track in tracks) {
            // Names equal but for case or spaces are one artist: the track once (a second copy made its key twice on "Show all")
            for (name in track.artists.distinctBy(::keyOf)) {
                val k = keyOf(name)
                if (k.isEmpty()) continue
                names.putIfAbsent(k, if (k == VARIOUS) various!! else name.trim())
                byArtist.getOrPut(k) { mutableListOf() } += track
            }
            // Various artists sort by their name in the app's language, not by a tag's
            val single = track.artists.singleOrNull()?.let(::keyOf)
            if (single != null && single != VARIOUS) track.artistSort?.let { sortTags.putIfAbsent(single, it) }
        }
        return names.map { (k, name) ->
            val ownAlbums = own[k].orEmpty().sortedWith(newestFirst)
            val ownKeys = ownAlbums.mapTo(HashSet()) { it.key }
            val artistTracks = byArtist[k].orEmpty()
            val appearsOn = artistTracks.mapNotNull { albumOf[it.documentUri] }
                .distinctBy { it.key }
                .filter { it.key !in ownKeys }
                .sortedWith(newestFirst)
            Artist(k, name, sortTags[k] ?: Albums.withoutArticle(name), ownAlbums, appearsOn, artistTracks)
        }
    }

    /** By sort name; [none] ("No artist"), when given, last, under [Sections.OTHER], as Genres keeps "No genre". */
    fun sort(artists: List<Artist>, locale: Locale, none: Artist? = null): Sorted<Artist> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }
        val keyed = artists.map { it to collator.getCollationKey(it.sortName) }.sortedBy { it.second }.map { it.first } + listOfNotNull(none)
        return Sorted(keyed, keyed.map { if (it.isNone) Sections.OTHER else Sections.letter(it.sortName, locale) })
    }
}
