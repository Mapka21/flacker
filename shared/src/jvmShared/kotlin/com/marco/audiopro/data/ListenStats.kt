package com.marco.audiopro.data

import com.marco.audiopro.data.subsonic.Song
import com.marco.audiopro.data.subsonic.SubsonicJson
import com.marco.audiopro.player.PlaybackState
import com.marco.audiopro.player.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters

/** Un día de escucha: cuántas canciones y cuántos segundos. */
@Serializable
data class DayListen(val plays: Int = 0, val secs: Long = 0)

/** Lo que se sabe de un disco o una canción para mostrarlo en el resumen. */
@Serializable
data class ListenItem(val title: String, val artist: String? = null, val cover: String? = null)

/**
 * Lo guardado. Por día (últimos ~400) y, por periodo ("2026-12" = mes, "2026-W49" = semana),
 * segundos por artista y por disco y veces por canción. [items] describe discos/canciones por id.
 */
@Serializable
data class ListenData(
    val days: Map<String, DayListen> = emptyMap(),
    val artists: Map<String, Map<String, Long>> = emptyMap(),
    val covers: Map<String, String> = emptyMap(),
    val albums: Map<String, Map<String, Long>> = emptyMap(),
    val songs: Map<String, Map<String, Int>> = emptyMap(),
    val items: Map<String, ListenItem> = emptyMap(),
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

/** Un periodo para el resumen (tipo Wrapped): esta semana, la pasada, este mes, el pasado. */
enum class RecapPeriod(val label: String) { WEEK("Esta semana"), LAST_WEEK("Semana pasada"), MONTH("Este mes"), LAST_MONTH("Mes pasado") }

/** El resumen de un periodo: horas, canciones, días, y los tops con portada. */
data class Recap(
    val title: String,
    val secs: Long,
    val plays: Int,
    val activeDays: Int,
    val topArtists: List<Pair<String, Long>>,
    val topAlbums: List<Pair<ListenItem, Long>>,
    val topSongs: List<Pair<ListenItem, Int>>,
    val artistCovers: Map<String, String>,
)

/**
 * Cuenta escuchas mirando el estado del reproductor: sólo suma tiempo en play y, al cambiar de
 * canción o de estado, cuenta la anterior si llegó a la mitad o a 4 minutos (mínimo 30 s).
 * Separado del reproductor para poder probarlo sin audio.
 */
class ListenCounter(private val onCount: (Song, Long) -> Unit) {
    private var current: Song? = null
    private var counted = false
    private var playedMs = 0L
    private var since: Long? = null

    fun update(st: PlaybackState, now: Long) {
        since?.let { playedMs += now - it }
        since = null
        val prev = current
        if (prev != null && !counted) {
            val dur = (prev.duration ?: 0) * 1000L
            val need = if (dur > 0) minOf(dur / 2, 240_000L) else 240_000L
            if (playedMs >= maxOf(30_000L, need)) { counted = true; onCount(prev, playedMs / 1000) }
        }
        val song = st.current?.takeIf { !it.isRadio && !it.isPreview }
        if (song?.id != current?.id) { current = song; counted = false; playedMs = 0L }
        if (st.isPlaying && current != null) since = now
    }
}

/**
 * Tus estadísticas de escucha, llevadas por Flacker mismo (sin Last.fm). Se guardan en los ajustes
 * del dispositivo: por día, y por semana y mes los artistas, discos y canciones (para el resumen).
 */
class ListenStats(private val settings: Settings) {
    private val key = "listen_stats"
    private val _data = MutableStateFlow(
        settings.getString(key)?.let { runCatching { SubsonicJson.decodeFromString(ListenData.serializer(), it) }.getOrNull() } ?: ListenData(),
    )
    val data: StateFlow<ListenData> = _data.asStateFlow()

    @Synchronized
    fun record(song: Song, secs: Long, today: LocalDate = LocalDate.now()) {
        val next = add(_data.value, song, secs, today)
        _data.value = next
        runCatching { settings.putString(key, SubsonicJson.encodeToString(ListenData.serializer(), next)) }
    }

    /** Mira el reproductor y cuenta lo que escuchas. */
    fun attach(player: PlayerController, scope: CoroutineScope) {
        val counter = ListenCounter { s, secs -> record(s, secs) }
        scope.launch { player.state.collect { counter.update(it, System.currentTimeMillis()) } }
    }

    companion object {
        fun monthKey(d: LocalDate) = YearMonth.from(d).toString()
        fun weekKey(d: LocalDate) = "%d-W%02d".format(d.get(IsoFields.WEEK_BASED_YEAR), d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))

        /** Suma una escucha a los datos (puro, para poder probarlo). */
        fun add(d: ListenData, song: Song, secs: Long, today: LocalDate): ListenData {
            val periods = listOf(monthKey(today), weekKey(today))
            val dayKey = today.toString()
            val day = d.days[dayKey] ?: DayListen()
            val days = (d.days + (dayKey to DayListen(day.plays + 1, day.secs + secs))).keepLast(400)
            val artist = song.artist?.takeIf { it.isNotBlank() }
            val albumId = song.albumId ?: song.album?.let { "name:$it" }
            fun <V> bump(m: Map<String, Map<String, V>>, id: String?, plus: (V?) -> V): Map<String, Map<String, V>> {
                if (id == null) return m
                var out = m
                periods.forEach { p -> val inner = out[p].orEmpty(); out = out + (p to (inner + (id to plus(inner[id])))) }
                return out.keepLastKeys()
            }
            val items = d.items
                .let { if (albumId != null) it + (albumId to ListenItem(song.album ?: "", artist, song.coverArt)) else it }
                .let { it + (song.id to ListenItem(song.title, artist, song.coverArt)) }
                .keepLast(1500)
            val covers = if (artist != null && song.coverArt != null) (d.covers + (artist to song.coverArt)).keepLast(400) else d.covers
            return ListenData(
                days = days,
                artists = bump(d.artists, artist) { (it ?: 0L) + secs },
                covers = covers,
                albums = bump(d.albums, albumId) { (it ?: 0L) + secs },
                songs = bump(d.songs, song.id) { (it ?: 0) + 1 },
                items = items,
            )
        }

        private fun <V> Map<String, V>.keepLast(n: Int): Map<String, V> = if (size <= n) this else entries.drop(size - n).associate { it.key to it.value }
        /** Guarda ~13 meses y ~12 semanas. */
        private fun <V> Map<String, V>.keepLastKeys(): Map<String, V> {
            val months = keys.filter { !it.contains("-W") }.sorted().takeLast(13).toSet()
            val weeks = keys.filter { it.contains("-W") }.sorted().takeLast(12).toSet()
            return filterKeys { it in months || it in weeks }
        }

        fun summarize(d: ListenData, today: LocalDate = LocalDate.now()): ListenSummary {
            val month = monthKey(today)
            var secs = 0L; var plays = 0
            d.days.forEach { (k, v) -> if (k.startsWith(month)) { secs += v.secs; plays += v.plays } }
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
            val top = d.artists[month]?.maxByOrNull { it.value }?.key
            return ListenSummary(secs, plays, last14, s, maxOf(best, s), top, top?.let { d.covers[it] })
        }

        /** El resumen (tipo Wrapped) de un periodo. */
        fun recap(d: ListenData, period: RecapPeriod, today: LocalDate = LocalDate.now()): Recap {
            val es = java.util.Locale.forLanguageTag("es-MX")
            val (key, from, to, title) = when (period) {
                RecapPeriod.WEEK, RecapPeriod.LAST_WEEK -> {
                    val ref = if (period == RecapPeriod.WEEK) today else today.minusWeeks(1)
                    val start = ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM", es)
                    Quad(weekKey(ref), start, start.plusDays(6), "Semana del ${start.format(fmt)} al ${start.plusDays(6).format(fmt)}")
                }
                RecapPeriod.MONTH, RecapPeriod.LAST_MONTH -> {
                    val ym = YearMonth.from(today).let { if (period == RecapPeriod.MONTH) it else it.minusMonths(1) }
                    Quad(ym.toString(), ym.atDay(1), ym.atEndOfMonth(), ym.month.getDisplayName(java.time.format.TextStyle.FULL, es).replaceFirstChar { it.uppercase() } + " ${ym.year}")
                }
            }
            var secs = 0L; var plays = 0; var active = 0
            var day = from
            while (!day.isAfter(to)) { d.days[day.toString()]?.let { secs += it.secs; plays += it.plays; if (it.plays > 0) active++ }; day = day.plusDays(1) }
            return Recap(
                title = title, secs = secs, plays = plays, activeDays = active,
                topArtists = d.artists[key].orEmpty().entries.sortedByDescending { it.value }.take(10).map { it.key to it.value },
                topAlbums = d.albums[key].orEmpty().entries.sortedByDescending { it.value }.take(9).mapNotNull { (id, v) -> d.items[id]?.let { it to v } },
                topSongs = d.songs[key].orEmpty().entries.sortedByDescending { it.value }.take(10).mapNotNull { (id, v) -> d.items[id]?.let { it to v } },
                artistCovers = d.covers,
            )
        }

        private data class Quad(val key: String, val from: LocalDate, val to: LocalDate, val title: String)
    }
}
