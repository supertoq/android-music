package io.github.supertoq.music.android.library

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import io.github.supertoq.music.android.data.LibraryTrack

class GenresTest {
    private fun track(
        path: String,
        album: String?,
        genres: List<String>,
        number: Int? = null,
        year: Int? = null,
        cover: Boolean = false,
    ) = LibraryTrack(
        documentUri = "doc:$path", folderUri = "tree", relativePath = path, title = path.substringAfterLast('/'),
        artists = listOf("A"), album = album, albumArtists = listOf("A"), trackNumber = number, discNumber = null,
        year = year, durationMs = 1000, compilation = false, titleSort = null, artistSort = null,
        albumSort = null, albumArtistSort = null, lastModified = 0, size = 1, hasEmbeddedCover = cover, genres = genres,
    )

    private fun build(vararg tracks: LibraryTrack): List<Genre> = Genres.build(tracks.toList(), Albums.group(tracks.toList()))

    @Test
    fun namesEqualButForCaseOrSpacesAreOneGenreWithTheTrackOnce() {
        val genres = build(
            track("X/1.flac", "X", listOf("Rock", " rock ")),
            track("X/2.flac", "X", listOf("ROCK")),
        )
        val rock = genres.single()
        assertEquals("Rock", rock.name)
        assertEquals(2, rock.tracks.size)
    }

    @Test
    fun aTagIsNotSplit() {
        val genres = build(track("X/1.flac", "X", listOf("Rock; Pop")))
        assertEquals(listOf("Rock; Pop"), genres.map { it.name })
    }

    @Test
    fun anAlbumOfSeveralGenresIsUnderEachAndPlaysOnlyTheGenresTracks() {
        val genres = build(
            track("X/1.flac", "X", listOf("Jazz"), number = 1),
            track("X/2.flac", "X", listOf("Blues"), number = 2),
            track("X/3.flac", "X", listOf("Jazz", "Blues"), number = 3),
        ).associateBy { it.key }
        assertEquals("X", genres.getValue("jazz").albums.single().title)
        assertEquals("X", genres.getValue("blues").albums.single().title)
        assertEquals(listOf("doc:X/1.flac", "doc:X/3.flac"), genres.getValue("jazz").playOrder().map { it.documentUri })
        assertEquals(listOf("doc:X/2.flac", "doc:X/3.flac"), genres.getValue("blues").playOrder().map { it.documentUri })
    }

    @Test
    fun albumsNewestFirstThenTheTracksOnNoAlbum() {
        val genre = build(
            track("Old/1.flac", "Old", listOf("Pop"), year = 1990),
            track("New/1.flac", "New", listOf("Pop"), year = 2020),
            track("Loose/b.flac", null, listOf("Pop")),
            track("Loose/a.flac", null, listOf("Pop")),
        ).single()
        assertEquals(listOf("New", "Old"), genre.albums.map { it.title })
        assertEquals(listOf("doc:Loose/a.flac", "doc:Loose/b.flac"), genre.looseTracks.map { it.documentUri })
        assertEquals(
            listOf("doc:New/1.flac", "doc:Old/1.flac", "doc:Loose/a.flac", "doc:Loose/b.flac"),
            genre.playOrder().map { it.documentUri },
        )
    }

    @Test
    fun tracksWithoutAGenreComeLastUnderTheirOwnHeader() {
        val sorted = Genres.sort(
            build(
                track("X/1.flac", "X", emptyList()),
                track("Y/1.flac", "Y", listOf("Ambient")),
                track("Z/1.flac", "Z", listOf("Blues")),
            ),
            Locale.ENGLISH,
        )
        assertEquals(listOf("ambient", "blues", Genres.NONE), sorted.items.map { it.key })
        assertTrue(sorted.items.last().isNone)
        assertEquals(listOf("A", "B", Sections.OTHER), sorted.sections)
    }

    @Test
    fun theMixedCoverTakesUpToFourAlbumsNewestFirst() {
        val genre = build(
            *(1..5).map { year -> track("A$year/1.flac", "A$year", listOf("Pop"), year = 2000 + year, cover = true) }.toTypedArray(),
        ).single()
        assertEquals(listOf("doc:A5/1.flac", "doc:A4/1.flac", "doc:A3/1.flac", "doc:A2/1.flac"), genre.coverTracks.map { it.documentUri })
    }
}
