package io.github.supertoq.music.android.library

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import io.github.supertoq.music.android.data.LibraryTrack

class ArtistsTracksTest {
    private val pl = Locale.forLanguageTag("pl")

    private fun track(
        path: String, title: String, artists: List<String>, album: String? = null, albumArtists: List<String> = emptyList(),
        number: Int? = null, year: Int? = null, artistSort: String? = null,
    ) = LibraryTrack(
        documentUri = "doc:$path", folderUri = "tree", relativePath = path, title = title, artists = artists, album = album,
        albumArtists = albumArtists, trackNumber = number, discNumber = null, year = year, durationMs = 1000, compilation = false,
        titleSort = null, artistSort = artistSort, albumSort = null, albumArtistSort = null, lastModified = 0, size = 1,
        hasEmbeddedCover = false,
    )

    private val library = listOf(
        track("a/1", "Pierwsza", listOf("Łona"), "Album Łony", listOf("Łona"), 1, 2019),
        track("a/2", "Druga", listOf("Łona", "Webber"), "Album Łony", listOf("Łona"), 2, 2019),
        track("c/1", "Lato", listOf("Lao Che"), "Hity", number = 1, year = 2024),
        track("c/2", "Zima", listOf("Łona"), "Hity", number = 2, year = 2024),
        track("x/1", "Singiel", listOf("Łona")),
        track("b/1", "Help", listOf("The Beatles"), "Help!", year = 1965),
    )

    @Test
    fun aTrackWithoutAnyArtistIsUnderNoArtistAndOnlyThat() {
        assertTrue(Artists.hasNone(track("n/1", "Bez nikogo", emptyList(), "Album")))
        assertTrue(Artists.hasNone(track("n/2", "Puste", listOf(" "), albumArtists = listOf(""))))
        // An album artist leads to it (their album), so it isn't without one
        assertFalse(Artists.hasNone(track("n/3", "Z albumu", emptyList(), "Album", listOf("Łona"))))
        assertFalse(Artists.hasNone(track("n/4", "Własny", listOf("Łona"))))
    }

    @Test
    fun noArtistComesLastUnderOther() {
        val loose = listOf(track("n/1", "Bez nikogo", emptyList()))
        val sorted = Artists.sort(Artists.build(library, Albums.group(library)), pl, Artists.none(loose))
        assertEquals(listOf("The Beatles", "Lao Che", "Łona", "Webber", ""), sorted.items.map { it.name })
        assertTrue(sorted.items.last().isNone)
        assertEquals(Sections.OTHER, sorted.sections.last())
        assertEquals(loose, sorted.items.last().tracks)
        // Without it, the list is as before
        assertFalse(Artists.sort(Artists.build(library, Albums.group(library)), pl).items.any { it.isNone })
    }

    @Test
    fun artistsHaveOwnAlbumsAppearancesAndTracks() {
        val artists = Artists.build(library, Albums.group(library)).associateBy { it.name }
        assertEquals(setOf("Łona", "Webber", "Lao Che", "The Beatles"), artists.keys)
        val lona = artists.getValue("Łona")
        assertEquals(listOf("Album Łony"), lona.ownAlbums.map { it.title })
        assertEquals(listOf("Hity"), lona.appearsOn.map { it.title })
        assertEquals(listOf("Zima"), lona.tracksOn(lona.appearsOn[0]).map { it.title })
        assertEquals(listOf("Pierwsza", "Druga", "Zima", "Singiel"), lona.playOrder().map { it.title })
        val webber = artists.getValue("Webber")
        assertEquals(listOf("Album Łony"), webber.appearsOn.map { it.title })
        assertFalse(artists.containsKey("Various artists"))
    }

    @Test
    fun variousArtistsAsAnArtistNameGatherTheTagsThatOnlySaySo() {
        val tagged = listOf(
            track("v/1", "Mix 1", listOf("DJ A"), "Techno", listOf("Various"), 1, 2001),
            track("v/2", "Mix 2", listOf("DJ B"), "Techno", listOf("Various"), 2, 2001),
            track("w/1", "Track", listOf("VA"), "Mixtape", listOf("V.A."), 1, 1999),
            track("w/2", "Track 2", listOf("Various Artists"), "Mixtape", listOf("V.A."), 2, 1999),
            track("c/1", "Lato", listOf("Lao Che"), "Hity", number = 1, year = 2024),
            track("c/2", "Zima", listOf("Łona"), "Hity", number = 2, year = 2024),
        )
        val albums = Albums.group(tagged)
        // Off: such an album artist tag names no one, an artist tag is a name like any other
        val off = Artists.build(tagged, albums).associateBy { it.name }
        assertEquals(setOf("DJ A", "DJ B", "VA", "Various Artists", "Lao Che", "Łona"), off.keys)
        // On: one artist with the albums so tagged as their own; Hity, a compilation without such a tag, stays no one's
        val on = Artists.build(tagged, albums, "Różni wykonawcy").associateBy { it.key }
        val various = on.getValue(Artists.VARIOUS)
        assertEquals("Różni wykonawcy", various.name)
        assertEquals(listOf("Techno", "Mixtape"), various.ownAlbums.map { it.title })
        assertEquals(listOf("Track", "Track 2"), various.tracksOn(various.ownAlbums[1]).map { it.title })
        assertTrue(various.appearsOn.isEmpty())
        assertFalse(on.containsKey(Artists.key("VA")))
        assertEquals(listOf("Techno"), on.getValue(Artists.key("DJ A")).appearsOn.map { it.title })
        // Opened by a track's tag or by the name in another language, the page finds them all the same
        assertEquals(various, Artists.find(on, "Various"))
        assertEquals(various, Artists.find(on, "Various artists"))
        assertEquals(on.getValue(Artists.key("Łona")), Artists.find(on, "Łona"))
        // Sorted by their name, as any artist
        val sorted = Artists.sort(on.values.toList(), pl)
        assertEquals("R", sorted.sections[sorted.items.indexOf(various)])
    }

    @Test
    fun artistOrderAndPolishSections() {
        val sorted = Artists.sort(Artists.build(library, Albums.group(library)), pl)
        assertEquals(listOf("The Beatles", "Lao Che", "Łona", "Webber"), sorted.items.map { it.name })
        assertEquals(listOf("B", "L", "Ł", "W"), sorted.sections)
    }

    @Test
    fun tracksByArtistThenAlbumThenNumber() {
        val sorted = Tracks.sort(library, TrackSort.ARTIST, pl)
        assertEquals(listOf("Help", "Lato", "Pierwsza", "Zima", "Singiel", "Druga"), sorted.items.map { it.title })
        val byTitle = Tracks.sort(library, TrackSort.TITLE, pl)
        assertEquals(listOf("Druga", "Help", "Lato", "Pierwsza", "Singiel", "Zima"), byTitle.items.map { it.title })
        assertEquals("D", byTitle.sections.first())
    }

    @Test
    fun tracksByPlaysThenTitle() {
        val counts = mapOf("doc:c/1" to 3, "doc:b/1" to 7, "doc:a/2" to 3)
        val sorted = Tracks.sort(library, TrackSort.MOST_PLAYED, pl, counts)
        // Most played first, ties and never-played ones by title
        assertEquals(listOf("Help", "Druga", "Lato", "Pierwsza", "Singiel", "Zima"), sorted.items.map { it.title })
    }
}
