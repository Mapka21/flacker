package com.marco.audiopro.data.info

import com.marco.audiopro.data.Settings
import com.marco.audiopro.data.meta.MusicBrainz
import com.marco.audiopro.data.subsonic.Album
import com.marco.audiopro.data.subsonic.Artist
import com.marco.audiopro.data.subsonic.SubsonicApi
import com.marco.audiopro.data.subsonic.SubsonicJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

enum class InfoSource(val label: String) { MUSICBRAINZ("MusicBrainz"), LASTFM("Last.fm"), WIKIPEDIA("Wikipedia"), CLAUDE("IA · Claude"), NONE("") }

@Serializable
data class AlbumSummary(
    val source: InfoSource = InfoSource.NONE,
    val text: String? = null,
    val tags: List<String> = emptyList(),
    val listeners: Long? = null,
    val playcount: Long? = null,
    val url: String? = null,
    val error: String? = null,
    val tagSource: InfoSource? = null,
)

@Serializable
data class ArtistMetadata(
    val biography: String? = null,
    val related: List<String> = emptyList(),
    val url: String? = null,
    val tags: List<String> = emptyList(),
)

data class ArtistDetails(val biography: String?, val source: InfoSource, val url: String?, val similar: List<Artist>)

/** Cada proveedor conserva sus propios resultados. Cambiar de fuente también funciona sin conexión. */
class AlbumInfoRepository(
    cacheDir: File,
    private val api: SubsonicApi,
    private val lastFm: LastFm,
    private val claude: ClaudeReviewer,
    private val settings: Settings,
    private val mb: MusicBrainz,
    private val wikipedia: Wikipedia,
) {
    private val dir = File(cacheDir, "albuminfo")
    private fun file(type: String, id: String) = File(dir, "$type-${UUID.nameUUIDFromBytes(id.toByteArray())}.json")

    private suspend inline fun <reified T> read(file: File): T? = withContext(Dispatchers.IO) {
        runCatching { SubsonicJson.decodeFromString<T>(file.readText()) }.getOrNull()
    }

    private suspend inline fun <reified T> save(file: File, value: T) = withContext(Dispatchers.IO) {
        runCatching {
            dir.mkdirs()
            val tmp = File.createTempFile("info-", ".tmp", dir)
            try {
                tmp.writeText(SubsonicJson.encodeToString(value))
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } finally { tmp.delete() }
        }
        Unit
    }

    private suspend inline fun <reified T> cached(file: File, useStaleOnFailure: Boolean = false, load: () -> T?): T? {
        val previous = read<T>(file)
        if (previous != null && System.currentTimeMillis() - file.lastModified() < 14L * 24 * 3600 * 1000) return previous
        return load()?.also { save(file, it) } ?: previous.takeIf { useStaleOnFailure }
    }

    suspend fun summary(album: Album): AlbumSummary {
        val prefs = settings.prefs.value
        val artist = album.artist.orEmpty()
        val id = "$artist\u0000${album.name}"
        val lf = prefs.metadataLastFmKey?.takeIf { artist.isNotBlank() }?.let { key ->
            cached(file("album-lf", id)) {
                lastFm.albumInfo(key, artist, album.name)?.let {
                    AlbumSummary(InfoSource.LASTFM, it.summary, it.tags, it.listeners, it.playcount, it.url, tagSource = InfoSource.LASTFM)
                }
            }
        }
        if (lf?.text != null) return lf
        val mbInfo = if (artist.isBlank()) null else cached(file("album-mb", id), useStaleOnFailure = true) {
            mb.albumMetadata(artist, album.name)?.let { data ->
                val wiki = wikipedia.summary(data.wikiLinks)
                AlbumSummary(
                    if (wiki != null) InfoSource.WIKIPEDIA else InfoSource.MUSICBRAINZ,
                    wiki?.first, data.tags, url = wiki?.second, tagSource = InfoSource.MUSICBRAINZ,
                ).takeIf { it.text != null || it.tags.isNotEmpty() }
            }
        }
        val base = (mbInfo ?: lf ?: AlbumSummary()).let {
            if (lf == null) it else it.copy(
                tags = lf.tags.ifEmpty { it.tags }, tagSource = if (lf.tags.isEmpty()) it.tagSource else InfoSource.LASTFM,
                listeners = lf.listeners, playcount = lf.playcount,
            )
        }
        if (base.text != null) return base

        // Conserva las reseñas de IA ya pagadas, incluso las guardadas por versiones anteriores.
        val legacy = File(dir, album.id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json")
        val generated = read<String>(file("claude", id)) ?: read<AlbumSummary>(legacy)?.takeIf { it.source == InfoSource.CLAUDE }?.text
        if (generated != null) return base.copy(source = InfoSource.CLAUDE, text = generated, url = null)
        if (prefs.anthropicKey.isNotBlank()) return generateWithClaude(album, base)
        return base.copy(error = "No hay una descripción publicada de este disco.")
    }

    suspend fun artistInfo(artist: Artist): ArtistDetails {
        val name = artist.name
        val lf = settings.prefs.value.metadataLastFmKey?.let { key ->
            cached(file("artist-lf", name)) { lastFm.artistInfo(key, name)?.takeIf { it.biography != null || it.related.isNotEmpty() } }
        }
        val mbInfo = if (lf?.biography == null || lf.related.isEmpty()) cached(file("artist-mb", name), useStaleOnFailure = true) {
            mb.artistMetadata(name)?.let { data ->
                val wiki = wikipedia.summary(data.wikiLinks)
                ArtistMetadata(wiki?.first, data.related, wiki?.second, data.tags)
                    .takeIf { it.biography != null || it.related.isNotEmpty() || it.tags.isNotEmpty() }
            }
        } else null
        val bio = lf?.takeIf { it.biography != null } ?: mbInfo
        val names = lf?.related.orEmpty().ifEmpty { mbInfo?.related.orEmpty() }
        val related = if (names.isEmpty()) emptyList() else {
            val library = libraryOrEmpty { api.artists() }.associateBy { it.name.lowercase() }
            names.mapNotNull { library[it.lowercase()] }.filter { it.id != artist.id }.distinctBy { it.id }.take(12)
        }
        // MusicBrainz documenta colaboraciones y grupos. Si ninguno está en la biblioteca, busca géneros compartidos.
        val similar = related.ifEmpty {
            val genres = mbInfo?.tags.orEmpty().take(2)
            genres.flatMap { genre -> libraryOrEmpty { api.albumList("byGenre", 50, extra = mapOf("genre" to genre)) } }
                .mapNotNull { album -> album.artistId?.let { id -> album.artist?.let { Artist(id, it) } } }
                .filter { it.id != artist.id }.distinctBy { it.id }.take(12)
        }
        val source = if (lf?.biography != null) InfoSource.LASTFM else InfoSource.WIKIPEDIA
        return ArtistDetails(bio?.biography, source, bio?.url, similar)
    }

    private suspend fun <T> libraryOrEmpty(load: suspend () -> List<T>): List<T> = try {
        load()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    suspend fun generateWithClaude(album: Album, base: AlbumSummary = AlbumSummary(), tags: List<String> = base.tags): AlbumSummary {
        val key = settings.prefs.value.anthropicKey
        if (key.isBlank()) return base.copy(error = "Falta la API key de Anthropic (Ajustes).")
        return try {
            val text = claude.review(key, album, tags)
            save(file("claude", "${album.artist.orEmpty()}\u0000${album.name}"), text)
            base.copy(source = InfoSource.CLAUDE, text = text, url = null, error = null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            base.copy(error = "No se pudo generar con IA: ${e.message}")
        }
    }
}
