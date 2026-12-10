package io.github.supertoq.music.android.ui.library

import org.junit.Assert.assertEquals
import org.junit.Test
import io.github.supertoq.music.android.ui.library.LibraryView.ALBUMS
import io.github.supertoq.music.android.ui.library.LibraryView.ARTISTS
import io.github.supertoq.music.android.ui.library.LibraryView.PLAYLISTS
import io.github.supertoq.music.android.ui.library.LibraryView.TRACKS

class LibraryViewOrderTest {
    @Test
    fun `nothing saved gives the default order`() {
        assertEquals(listOf(TRACKS, ARTISTS, ALBUMS, PLAYLISTS), LibraryView.order(null))
        assertEquals(listOf(TRACKS, ARTISTS, ALBUMS, PLAYLISTS), LibraryView.order(""))
    }

    @Test
    fun `a saved order round-trips`() {
        val order = listOf(PLAYLISTS, ALBUMS, ARTISTS, TRACKS)
        assertEquals(order, LibraryView.order(LibraryView.save(order)))
    }

    @Test
    fun `unknown and repeated names are dropped and missing views appended`() {
        assertEquals(listOf(PLAYLISTS, TRACKS, ARTISTS, ALBUMS), LibraryView.order("PLAYLISTS,FOLDERS,PLAYLISTS,TRACKS"))
    }
}
