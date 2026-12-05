package com.marco.audiopro.data

import com.marco.audiopro.data.subsonic.Song
import com.marco.audiopro.data.subsonic.SubsonicJson
import com.marco.audiopro.player.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth

/** Un día de escucha: cuántas canciones y cuántos segundos. */
@Serializable
data class DayListen(val plays: Int = 0, val secs: Long = 0)

/** Lo guardado: por día (últimos ~400) y, por mes, segundos por artista (con una portada de ejemplo). */
@Serializable
data class ListenData(
    val days: Map<String, DayListen> = emptyMap(),
    val artists: Map<String, Map<String, Long>> = emptyMap(),
    val covers: Map<String, String> = emptyMap(),
)

/** Resumen listo para el Inicio. */
data class ListenSummary(
    val monthSecs: Long,
    val monthPlays: Int,
    /** Segundos por día de los últimos 14 (el último es hoy). */
    val last14: List<Long>,
    val streak: Int,
    val bestStreak: Int,
    val topArtist: String?,
    val topArtistCover: String?,
)

/**
 * Tus estadísticas de escucha, llevadas por Flacker mismo (sin Last.fm): una canción cuenta
 * cuando la oíste la mitad o 4 minutos (como un scrobble). Se guardan en los ajustes del
 * dispositivo, por día y por artista del mes.
 */
class ListenStats(private val settings: Settings) {
    private val key = "listen_stats"
    private val _data = MutableStateFlow(
        settings.getString(key)?.let { runCatching { SubsonicJson.decodeFromString(ListenData.serializer(), it) }.getOrNull() } ?: ListenData(),
    )
    val data: StateFlow<ListenData> = _data.asStateFlow()

    @Synchronized
    fun record(song: Song, secs: Long) {
        val d = _data.value
        val today = LocalDate.now().toString()
        val month = YearMonth.now().toString()
        val day = d.days[today] ?: DayListen()
        val days = (d.days + (today to DayListen(day.plays + 1, day.secs + secs)))
            .let { all -> if (all.size > 400) all.toSortedMap().entries.drop(all.size - 400).associate { it.key to it.value } else all }
        val artist = song.artist?.takeIf { it.isNotBlank() }
        val artists = if (artist == null) d.artists else {
            val m = d.artists[month].orEmpty()
            (d.artists + (month to (m + (artist to (m[artist] ?: 0L) + secs)))).let { a -> a.filterKeys { it >= YearMonth.now().minusMonths(13).toString() } }
        }
        val covers = if (artist != null && song.coverArt != null) (d.covers + (artist to song.coverArt)).let { c -> if (c.size > 300) c.entries.drop(c.size - 300).associate { it.key to it.value } else c } else d.covers
        val next = ListenData(days, artists, covers)
        _data.value = next
        runCatching { settings.putString(key, SubsonicJson.encodeToString(ListenData.serializer(), next)) }
    }

    /**
     * Mira el reproductor: mide cuánto sonó cada canción (sólo el tiempo en play) y, al cambiar
     * de canción o de estado, la cuenta si llegó a la mitad o a 4 minutos (mínimo 30 s).
     */
    fun attach(player: PlayerController, scope: CoroutineScope) {
        scope.launch {
            var current: Song? = null
            var counted = false
            var playedMs = 0L
            var since: Long? = null
            player.state.collect { st ->
                val now = System.currentTimeMillis()
                since?.let { playedMs += now - it }
                since = null
                // Primero, ¿la que venía sonando ya cuenta? (antes de pasar a la siguiente)
                val prev = current
                if (prev != null && !counted) {
                    val dur = (prev.duration ?: 0) * 1000L
                    val need = if (dur > 0) minOf(dur / 2, 240_000L) else 240_000L
                    if (playedMs >= maxOf(30_000L, need)) { counted = true; record(prev, playedMs / 1000) }
                }
                val song = st.current?.takeIf { !it.isRadio && !it.isPreview }
                if (song?.id != current?.id) {
                    current = song; counted = false; playedMs = 0L
                }
                if (st.isPlaying && current != null) since = now
            }
        }
    }

    companion object {
        fun summarize(d: ListenData, today: LocalDate = LocalDate.now()): ListenSummary {
            val month = YearMonth.from(today)
            var secs = 0L; var plays = 0
            d.days.forEach { (k, v) -> if (k.startsWith(month.toString())) { secs += v.secs; plays += v.plays } }
            val last14 = (13 downTo 0).map { d.days[today.minusDays(it.toLong()).toString()]?.secs ?: 0L }
            fun has(x: LocalDate) = (d.days[x.toString()]?.plays ?: 0) > 0
            var s = 0; var x = if (has(today)) today else today.minusDays(1)
            while (has(x)) { s++; x = x.minusDays(1) }
            var best = 0; var run = 0; var prev: LocalDate? = null
            d.days.keys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted().forEach { day ->
                if ((d.days[day.toString()]?.plays ?: 0) == 0) return@forEach
                run = if (prev != null && prev!!.plusDays(1) == day) run + 1 else 1
                best = maxOf(best, run); prev = day
            }
            val top = d.artists[month.toString()]?.maxByOrNull { it.value }?.key
            return ListenSummary(secs, plays, last14, s, maxOf(best, s), top, top?.let { d.covers[it] })
        }
    }
}
