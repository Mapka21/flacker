package com.marco.audiopro.data

import com.marco.audiopro.data.subsonic.Song
import com.marco.audiopro.player.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ListenStatsTest {
    private val a = Song("a", title = "Uno", album = "Disco A", albumId = "al1", artist = "Artista X", duration = 200, coverArt = "c1")
    private val b = Song("b", title = "Dos", album = "Disco B", albumId = "al2", artist = "Artista Y", duration = 600, coverArt = "c2")

    @Test fun cuentaAlaMitadYNoAntes() {
        val counted = mutableListOf<Pair<String, Long>>()
        val c = ListenCounter { s, secs -> counted += s.id to secs }
        c.update(PlaybackState(current = a, isPlaying = true), 0)
        c.update(PlaybackState(current = a, isPlaying = false), 60_000) // pausa a los 60 s: aún no (mitad = 100 s)
        assertTrue(counted.isEmpty())
        c.update(PlaybackState(current = a, isPlaying = true), 70_000)
        c.update(PlaybackState(current = b, isPlaying = true), 120_000) // 110 s en play: ya cuenta "a"
        assertEquals(listOf("a" to 110L), counted)
        // Una larga: cuenta a los 4 min aunque no llegue a la mitad.
        c.update(PlaybackState(current = a, isPlaying = true), 120_000 + 241_000)
        assertEquals("b", counted.last().first)
    }

    @Test fun noCuentaLoQueNoSono() {
        val counted = mutableListOf<String>()
        val c = ListenCounter { s, _ -> counted += s.id }
        c.update(PlaybackState(current = a, isPlaying = false), 0)
        c.update(PlaybackState(current = b, isPlaying = false), 500_000) // estuvo en pausa todo el tiempo
        assertTrue(counted.isEmpty())
    }

    @Test fun resumenDeLaSemanaYElMes() {
        val day = LocalDate.of(2026, 12, 4)
        var d = ListenData()
        repeat(3) { d = ListenStats.add(d, a, 200, day) }
        d = ListenStats.add(d, b, 600, day.minusDays(1))
        val week = ListenStats.recap(d, RecapPeriod.WEEK, day)
        assertEquals(4, week.plays)
        assertEquals(2, week.activeDays)
        assertEquals(600L, week.topArtists.first().second) // X: 3 × 200 s; Y: 600 s
        assertEquals(setOf("Artista X", "Artista Y"), week.topArtists.map { it.first }.toSet())
        assertEquals("Uno", week.topSongs.first().first.title)
        assertEquals(2, week.topAlbums.size)
        val s = ListenStats.summarize(d, day)
        assertEquals(2, s.streak)
        assertEquals(1200L, s.monthSecs)
    }
}
