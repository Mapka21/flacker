package com.marco.audiopro.data.subsonic

import com.marco.audiopro.data.ServerAccount
import com.marco.audiopro.data.StreamQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.security.SecureRandom

class SubsonicException(message: String) : Exception(message)

val SubsonicJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
}

/**
 * Cliente mínimo de la API Subsonic/OpenSubsonic que expone Navidrome.
 * Auth por token: t = md5(password + salt). La sal se fija al iniciar sesión,
 * así las URLs de stream y portadas son estables y se pueden cachear.
 */
class SubsonicApi(private val http: OkHttpClient, private val accountProvider: () -> ServerAccount?) {

    private val account: ServerAccount
        get() = accountProvider() ?: throw SubsonicException("No hay servidor configurado")

    private fun url(endpoint: String, params: Map<String, Any?> = emptyMap(), acc: ServerAccount = account): HttpUrl {
        val b = (acc.url.trimEnd('/') + "/rest/" + endpoint).toHttpUrl().newBuilder()
            .addQueryParameter("u", acc.user)
            .addQueryParameter("t", acc.token)
            .addQueryParameter("s", acc.salt)
            .addQueryParameter("v", "1.16.1")
            .addQueryParameter("c", "Flacker")
            .addQueryParameter("f", "json")
        params.forEach { (k, v) -> if (v != null) b.addQueryParameter(k, v.toString()) }
        return b.build()
    }

    private suspend fun call(endpoint: String, params: Map<String, Any?> = emptyMap(), acc: ServerAccount = account): JsonObject =
        callUrl(url(endpoint, params, acc))

    /** Para endpoints con parámetros repetidos (songId=…&songId=…). */
    private suspend fun callUrl(u: HttpUrl): JsonObject =
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url(u).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw SubsonicException("HTTP ${resp.code}")
                val body = resp.body?.string() ?: throw SubsonicException("Respuesta vacía")
                val root = SubsonicJson.parseToJsonElement(body).jsonObject["subsonic-response"]?.jsonObject
                    ?: throw SubsonicException("Respuesta inválida (¿es un servidor Subsonic?)")
                if (root["status"]?.jsonPrimitive?.content != "ok") {
                    val err = root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                    throw SubsonicException(err ?: "Error del servidor")
                }
                root
            }
        }

    private suspend inline fun <reified T> get(endpoint: String, key: String, params: Map<String, Any?> = emptyMap(), default: T): T {
        val el: JsonElement = call(endpoint, params)[key] ?: return default
        return SubsonicJson.decodeFromJsonElement(el)
    }

    suspend fun ping(acc: ServerAccount) { call("ping", acc = acc) }

    suspend fun albumList(type: String, size: Int = 40, offset: Int = 0, extra: Map<String, Any?> = emptyMap()): List<Album> =
        get<AlbumList>("getAlbumList2", "albumList2", mapOf("type" to type, "size" to size, "offset" to offset) + extra, AlbumList()).album

    /** Pide al servidor que vuelva a leer los archivos (después de arreglar metadatos). */
    suspend fun startScan() { runCatching { call("startScan") } }

    suspend fun genres(): List<Genre> = get("getGenres", "genres", default = Genres()).genre

    suspend fun album(id: String): Album = get("getAlbum", "album", mapOf("id" to id), Album(id))

    suspend fun artists(): List<Artist> = get("getArtists", "artists", default = ArtistsID3()).index.flatMap { it.artist }

    suspend fun artist(id: String): Artist = get("getArtist", "artist", mapOf("id" to id), Artist(id))

    suspend fun artistInfo(id: String): ArtistInfo =
        runCatching { get("getArtistInfo2", "artistInfo2", mapOf("id" to id, "count" to 12), ArtistInfo()) }.getOrDefault(ArtistInfo())

    suspend fun albumInfo(id: String): AlbumInfo =
        runCatching { get("getAlbumInfo2", "albumInfo", mapOf("id" to id), AlbumInfo()) }.getOrDefault(AlbumInfo())

    suspend fun search(query: String): SearchResult =
        get("search3", "searchResult3", mapOf("query" to query, "artistCount" to 10, "albumCount" to 20, "songCount" to 30), SearchResult())

    suspend fun playlists(): List<Playlist> = get("getPlaylists", "playlists", default = Playlists()).playlist

    suspend fun playlist(id: String): Playlist = get("getPlaylist", "playlist", mapOf("id" to id), Playlist(id))

    /** Crea una playlist (opcionalmente ya con canciones) y la regresa. */
    suspend fun createPlaylist(name: String, songIds: List<String> = emptyList()): Playlist {
        val b = url("createPlaylist", mapOf("name" to name)).newBuilder()
        songIds.forEach { b.addQueryParameter("songId", it) }
        val root = callUrl(b.build())
        return root["playlist"]?.let { SubsonicJson.decodeFromJsonElement<Playlist>(it) } ?: Playlist("", name)
    }

    /** Renombra, agrega canciones al final y/o quita por posición. */
    suspend fun updatePlaylist(id: String, name: String? = null, add: List<String> = emptyList(), removeIndexes: List<Int> = emptyList()) {
        val b = url("updatePlaylist", mapOf("playlistId" to id, "name" to name)).newBuilder()
        add.forEach { b.addQueryParameter("songIdToAdd", it) }
        removeIndexes.forEach { b.addQueryParameter("songIndexToRemove", it.toString()) }
        callUrl(b.build())
    }

    suspend fun deletePlaylist(id: String) { call("deletePlaylist", mapOf("id" to id)) }

    /** Todas las canciones de la biblioteca, por páginas (Navidrome acepta búsqueda vacía). */
    suspend fun allSongs(offset: Int, count: Int = 200): List<Song> =
        get<SearchResult>(
            "search3", "searchResult3",
            mapOf("query" to "", "artistCount" to 0, "albumCount" to 0, "songCount" to count, "songOffset" to offset),
            SearchResult(),
        ).song

    suspend fun randomSongs(size: Int = 50): List<Song> = get("getRandomSongs", "randomSongs", mapOf("size" to size), RandomSongs()).song

    suspend fun lyrics(songId: String): StructuredLyrics? = runCatching {
        get("getLyricsBySongId", "lyricsList", mapOf("id" to songId), LyricsList()).structuredLyrics
            .sortedByDescending { it.synced }.firstOrNull { it.line.isNotEmpty() }
    }.getOrNull()

    /** Canciones parecidas (Last.fm vía Navidrome): base de la "radio" de una canción. */
    suspend fun similarSongs(id: String, count: Int = 50): List<Song> = runCatching {
        get("getSimilarSongs2", "similarSongs2", mapOf("id" to id, "count" to count), RandomSongs()).song
    }.getOrDefault(emptyList())

    /** Las más escuchadas de un artista (Last.fm vía Navidrome), como "Populares" de Spotify. */
    suspend fun topSongs(artist: String, count: Int = 10): List<Song> = runCatching {
        get("getTopSongs", "topSongs", mapOf("artist" to artist, "count" to count), RandomSongs()).song
    }.getOrDefault(emptyList())

    /** Todo lo marcado con "me gusta" (canciones, álbumes y artistas). */
    suspend fun starred(): SearchResult = get("getStarred2", "starred2", default = SearchResult())

    suspend fun star(id: String, starred: Boolean) { call(if (starred) "star" else "unstar", mapOf("id" to id)) }

    /**
     * Cola de scrobbles sin pérdida ([com.marco.audiopro.data.ScrobbleQueue]); si está puesta, los
     * scrobbles completos pasan por ella (se guardan si no hay red).
     */
    var offlineQueue: com.marco.audiopro.data.ScrobbleQueue? = null

    /** -Dflacker.noScrobble=true: no avisa nada de lo que suena (para grabar demos sin ensuciar tus estadísticas). */
    private val noScrobble = System.getProperty("flacker.noScrobble") == "true"

    suspend fun scrobble(id: String, submission: Boolean) {
        if (noScrobble) return
        if (id.startsWith("dz:") || id.startsWith("radio:") || id.startsWith("peer:")) return // muestras, radio y lo de otro dispositivo: no son de tu servidor
        val q = offlineQueue
        if (submission && q != null) { q.submit(id); return }
        runCatching { call("scrobble", mapOf("id" to id, "submission" to submission, "time" to System.currentTimeMillis())) }
    }

    /** Scrobble completo con su hora original (ms). true si el servidor lo recibió. */
    suspend fun scrobbleAt(id: String, timeMs: Long): Boolean =
        !noScrobble && runCatching { call("scrobble", mapOf("id" to id, "submission" to true, "time" to timeMs)) }.isSuccess

    fun coverUrl(coverArt: String?, size: Int = 600): String? =
        // Las muestras de Descubrir ya traen la URL de su portada.
        if (coverArt?.startsWith("http") == true) coverArt
        else coverArt?.let { runCatching { url("getCoverArt", mapOf("id" to it, "size" to size)).toString() }.getOrNull() }

    fun streamUrl(id: String, quality: StreamQuality): String =
        url(
            "stream",
            mapOf(
                "id" to id,
                "format" to quality.format,
                "maxBitRate" to quality.maxBitRate.takeIf { it > 0 },
            ),
        ).toString()

    /** El archivo original tal cual (para mandarlo a otro dispositivo). */
    fun downloadUrl(id: String): String = url("download", mapOf("id" to id)).toString()

    companion object {
        fun login(url: String, user: String, password: String): ServerAccount {
            val bytes = ByteArray(8).also { SecureRandom().nextBytes(it) }
            val salt = bytes.joinToString("") { "%02x".format(it) }
            val token = MessageDigest.getInstance("MD5").digest((password + salt).toByteArray())
                .joinToString("") { "%02x".format(it) }
            var u = url.trim().trimEnd('/')
            if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
            return ServerAccount(u, user.trim(), salt, token)
        }
    }
}
