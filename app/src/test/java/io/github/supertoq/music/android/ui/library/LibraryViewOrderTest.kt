package io.github.supertoq.music.android.ui.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import io.github.supertoq.music.android.ui.library.LibraryView.ALBUMS
import io.github.supertoq.music.android.ui.library.LibraryView.ARTISTS
import io.github.supertoq.music.android.ui.library.LibraryView.GENRES
import io.github.supertoq.music.android.ui.library.LibraryView.PLAYLISTS

class LibraryViewOrderTest {
    @Test
    fun `nothing saved gives the default order`() {
        assertEquals(listOf(GENRES, ARTISTS, ALBUMS, PLAYLISTS), LibraryView.order(null))
        assertEquals(listOf(GENRES, ARTISTS, ALBUMS, PLAYLISTS), LibraryView.order(""))
    }

    @Test
    fun `a saved order round-trips`() {
        val order = listOf(PLAYLISTS, ALBUMS, ARTISTS, GENRES)
        assertEquals(order, LibraryView.order(LibraryView.save(order)))
    }

    @Test
    fun `unknown and repeated names are dropped and missing views appended`() {
        assertEquals(listOf(PLAYLISTS, GENRES, ARTISTS, ALBUMS), LibraryView.order("PLAYLISTS,FOLDERS,PLAYLISTS,GENRES"))
    }

    @Test
    fun `a saved order from before Genres has Genres where Tracks was`() {
        assertEquals(listOf(PLAYLISTS, GENRES, ALBUMS, ARTISTS), LibraryView.order("PLAYLISTS,TRACKS,ALBUMS,ARTISTS"))
    }

    @Test
    fun `Tracks is not shown, even when saved beside Genres`() {
        assertEquals(listOf(GENRES, ALBUMS, ARTISTS, PLAYLISTS), LibraryView.order("GENRES,TRACKS,ALBUMS,ARTISTS"))
        assertNull(LibraryView.shownNamed("TRACKS"))
    }
}
