package com.repromusic.app

import com.repromusic.app.library.Folder
import com.repromusic.app.library.ROOT_KEY
import com.repromusic.app.library.Snapshot
import com.repromusic.app.library.Track
import com.repromusic.app.library.sortedNatural
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryTest {
    private fun track(id: Long, title: String, file: String, rel: String = "Musica/Rock/") =
        Track(id, title, "", "", 0, 1000, file, "vol", rel)

    private fun snapshotOf(vararg tracks: Track): Snapshot {
        val root = Folder(ROOT_KEY, "Mi musica", null, false)
        val folder = Folder("vol:Musica/Rock/", "Rock", ROOT_KEY, false)
        folder.tracks = tracks.toList().sortedNatural { it.fileName }
        folder.totalTracks = tracks.size
        root.subfolders = listOf(folder.key)
        root.totalTracks = tracks.size
        return Snapshot(tracks.associateBy { it.id }, mapOf(ROOT_KEY to root, folder.key to folder))
    }

    @Test
    fun naturalOrderComparesNumbersByValueAndIgnoresCaseAndAccents() {
        assertEquals(listOf("2 b", "10 a"), listOf("10 a", "2 b").sortedNatural { it })
        assertEquals(listOf("Ana", "Él", "ema"), listOf("ema", "Él", "Ana").sortedNatural { it })
        assertEquals(listOf("01 x", "02 x", "10 x"), listOf("10 x", "01 x", "02 x").sortedNatural { it })
    }

    @Test
    fun folderOrderIsByFileName() {
        val s = snapshotOf(track(1, "Zeta", "03 zeta.mp3"), track(2, "Alfa", "01 alfa.mp3"), track(3, "Beta", "02 beta.mp3"))
        assertEquals(listOf(2L, 3L, 1L), s.playOrder("vol:Musica/Rock/", false, emptySet()).map { it.id })
    }

    @Test
    fun favoritesGoFirstSortedAlphabeticallyByTitle() {
        val a = track(1, "Zeta", "01 zeta.mp3")
        val b = track(2, "Beta", "02 beta.mp3")
        val c = track(3, "Alfa", "03 alfa.mp3")
        val d = track(4, "Gamma", "04 gamma.mp3")
        val s = snapshotOf(a, b, c, d)
        val favs = setOf(a.favKey, c.favKey) // Zeta y Alfa
        // Favoritas (Alfa, Zeta) y despues el resto en su orden de carpeta (Beta, Gamma).
        assertEquals(listOf(3L, 1L, 2L, 4L), s.playOrder("vol:Musica/Rock/", false, favs).map { it.id })
    }

    @Test
    fun quitarFavoritaLaDevuelveASuSitio() {
        val a = track(1, "Zeta", "01 zeta.mp3")
        val b = track(2, "Beta", "02 beta.mp3")
        val s = snapshotOf(a, b)
        assertEquals(listOf(1L, 2L), s.playOrder("vol:Musica/Rock/", false, emptySet()).map { it.id })
        assertEquals(listOf(2L, 1L), s.playOrder("vol:Musica/Rock/", false, setOf(b.favKey)).map { it.id })
    }
}
