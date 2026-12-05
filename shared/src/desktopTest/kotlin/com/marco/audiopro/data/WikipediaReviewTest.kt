package com.marco.audiopro.data

import com.marco.audiopro.data.info.AlbumInfoRepository
import com.marco.audiopro.data.info.ClaudeReviewer
import com.marco.audiopro.data.info.InfoSource
import com.marco.audiopro.data.info.LastFm
import com.marco.audiopro.data.info.Wikipedia
import com.marco.audiopro.data.meta.MusicBrainz
import com.marco.audiopro.data.subsonic.Album
import com.marco.audiopro.data.subsonic.Artist
import com.marco.audiopro.data.subsonic.SubsonicApi
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Respuestas locales de las APIs. El interceptor contesta incluso las rutas desconocidas. */
class WikipediaReviewTest {
    @get:Rule val tmp = TemporaryFolder()
    private val calls = mutableListOf<HttpUrl>()
    private var lastFm = 200 to """{"error":33,"message":"Pro Required"}"""
    private var spanish = 200 to """{"type":"standard","extract":"Descripción en español."}"""
    private val http = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        val url = request.url
        calls += url
        val (code, json) = when {
            url.host == "ws.audioscrobbler.com" -> lastFm
            url.encodedPath == "/ws/2/release-group" -> 200 to """{"release-groups":[{"id":"grupo","title":"Disco","artist-credit":[{"name":"Banda"}],"score":100}]}"""
            url.encodedPath == "/ws/2/release-group/grupo" -> 200 to """{"genres":[{"name":"rock","count":3}],"tags":[{"name":"rock","count":2},{"name":"en vivo","count":1}],"relations":[{"type":"wikidata","url":{"resource":"https://www.wikidata.org/wiki/Q123"}}]}"""
            url.encodedPath == "/ws/2/artist" -> 200 to """{"artists":[{"id":"banda","name":"Banda","score":100}]}"""
            url.encodedPath == "/ws/2/artist/banda" -> 200 to """{"relations":[{"type":"wikipedia","url":{"resource":"https://es.wikipedia.org/wiki/Banda"}},{"type":"collaboration","artist":{"name":"Otra banda"}}]}"""
            url.host == "www.wikidata.org" -> 200 to """{"entities":{"Q123":{"sitelinks":{"eswiki":{"title":"Disco (álbum)"},"enwiki":{"title":"Disco (album)"}}}}}"""
            url.host == "es.wikipedia.org" -> spanish
            url.host == "en.wikipedia.org" -> 200 to """{"type":"standard","extract":"English description."}"""
            url.encodedPath == "/rest/getArtists" -> 200 to """{"subsonic-response":{"status":"ok","artists":{"index":[{"artist":[{"id":"2","name":"Otra banda"}]}]}}}"""
            else -> 404 to "{}"
        }
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("Prueba")
            .body(json.toResponseBody()).build()
    }.build()

    private val store = object : KeyValueStore {
        val values = mutableMapOf<String, Any?>()
        override fun getString(key: String) = values[key] as? String
        override fun getFloat(key: String, def: Float) = values[key] as? Float ?: def
        override fun getInt(key: String, def: Int) = values[key] as? Int ?: def
        override fun getBoolean(key: String, def: Boolean) = values[key] as? Boolean ?: def
        override fun edit(values: Map<String, Any?>) { this.values.putAll(values) }
    }
    private val settings = Settings(store)
    private val album = Album("1", "Disco", "Banda")
    private fun repo() = AlbumInfoRepository(
        tmp.root, SubsonicApi(http) { ServerAccount("https://biblioteca.test", "user", "sal", "prueba") },
        LastFm(http), ClaudeReviewer(), settings, MusicBrainz(http), Wikipedia(http),
    )

    @Test fun usaMusicBrainzPorDefectoYGuardaLaFicha() = runBlocking {
        settings.updatePrefs { it.copy(lastFmKey = "prueba") }
        val summary = repo().summary(album)
        assertEquals(InfoSource.WIKIPEDIA, summary.source)
        assertEquals("Descripción en español.", summary.text)
        assertEquals(listOf("rock", "en vivo"), summary.tags)
        assertEquals(InfoSource.MUSICBRAINZ, summary.tagSource)
        assertTrue(calls.none { it.host in setOf("ws.audioscrobbler.com", "en.wikipedia.org") })
        assertEquals("Disco_(álbum)", calls.last().pathSegments.last())
        calls.clear()
        assertEquals(summary, repo().summary(album))
        settings.updatePrefs { it.copy(metadataProvider = MetadataProvider.LASTFM, lastFmKey = "") }
        assertEquals(summary, repo().summary(album))
        assertTrue(calls.isEmpty())
    }

    @Test fun errorProYErrorHttpRecuperanLaFichaEnIngles() = runBlocking {
        settings.updatePrefs { it.copy(metadataProvider = MetadataProvider.LASTFM, lastFmKey = "prueba") }
        assertEquals(MetadataProvider.LASTFM, Settings(store).prefs.value.metadataProvider)
        spanish = 404 to "{}"
        val summary = repo().summary(album)
        assertEquals("English description.", summary.text)
        assertEquals("ws.audioscrobbler.com", calls.first().host)
        calls.clear()
        lastFm = 503 to "{}"
        assertEquals(summary, repo().summary(album))
        assertEquals(listOf("ws.audioscrobbler.com"), calls.map { it.host })
        lastFm = 200 to """{"album":{"wiki":{"summary":"Una reseña de Last.fm que sí tiene suficiente texto para mostrar."},"listeners":"12"}}"""
        val paid = repo().summary(album)
        assertEquals(InfoSource.LASTFM, paid.source)
        assertEquals(12L, paid.listeners)
        settings.updatePrefs { it.copy(metadataProvider = MetadataProvider.MUSICBRAINZ) }
        assertEquals(summary, repo().summary(album))
    }

    @Test fun ignoraElDiscoDeOtroArtista() = runBlocking {
        assertNull(repo().summary(album.copy(artist = "Otro")).text)
        assertEquals(listOf("/ws/2/release-group"), calls.map { it.encodedPath })
    }

    @Test fun resuelveBiografiaYRelacionConIdDeLaBibliotecaTrasError33() = runBlocking {
        settings.updatePrefs { it.copy(metadataProvider = MetadataProvider.LASTFM, lastFmKey = "prueba") }
        val info = repo().artistInfo(Artist("1", "Banda"))
        assertEquals("artist.getinfo", calls.first().queryParameter("method"))
        assertEquals("Descripción en español.", info.biography)
        assertEquals(listOf("2"), info.similar.map { it.id })
    }
}
