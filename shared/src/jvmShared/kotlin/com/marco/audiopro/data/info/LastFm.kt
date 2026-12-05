package com.marco.audiopro.data.info

import com.marco.audiopro.data.subsonic.SubsonicJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

data class LastFmAlbum(
    val summary: String?,
    val tags: List<String>,
    val listeners: Long?,
    val playcount: Long?,
    val url: String?,
)

class LastFm(private val http: OkHttpClient) {

    suspend fun albumInfo(apiKey: String, artist: String, album: String): LastFmAlbum? {
        val params = mapOf("artist" to artist, "album" to album)
        val data = fetch(apiKey, "album", params, "es") ?: return null
        val text = description(data["wiki"]) ?: fetch(apiKey, "album", params, null)?.let { description(it["wiki"]) }
        return LastFmAlbum(
            text, names(data["tags"], "tag").take(8), data.str("listeners")?.toLongOrNull(),
            data.str("playcount")?.toLongOrNull(), data.str("url"),
        )
    }

    suspend fun artistInfo(apiKey: String, artist: String): ArtistMetadata? {
        val params = mapOf("artist" to artist)
        val data = fetch(apiKey, "artist", params, "es") ?: return null
        val text = description(data["bio"]) ?: fetch(apiKey, "artist", params, null)?.let { description(it["bio"]) }
        return ArtistMetadata(text, names(data["similar"], "artist"), data.str("url"))
    }

    private fun description(element: JsonElement?): String? {
        val wiki = element as? JsonObject ?: return null
        return listOfNotNull(wiki.str("content"), wiki.str("summary")).map(::cleanLastFmText)
            .maxByOrNull { it.length }?.takeIf { it.length > 40 }
    }

    /** Last.fm a veces devuelve un objeto suelto o una cadena vacía en lugar de una lista. */
    private fun names(container: JsonElement?, field: String): List<String> =
        when (val value = (container as? JsonObject)?.get(field)) {
            is JsonArray -> value.filterIsInstance<JsonObject>().mapNotNull { it.str("name") }
            is JsonObject -> listOfNotNull(value.str("name"))
            else -> emptyList()
        }

    private suspend fun fetch(apiKey: String, entity: String, params: Map<String, String>, lang: String?): JsonObject? =
        withContext(Dispatchers.IO) {
            val url = "https://ws.audioscrobbler.com/2.0/".toHttpUrl().newBuilder()
                .addQueryParameter("method", "$entity.getinfo").addQueryParameter("api_key", apiKey)
                .addQueryParameter("autocorrect", "1").addQueryParameter("format", "json")
                .apply {
                    params.forEach { (k, v) -> addQueryParameter(k, v) }
                    if (lang != null) addQueryParameter("lang", lang)
                }.build()
            runCatching {
                http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) return@use null
                    val root = r.body?.let { SubsonicJson.parseToJsonElement(it.string()) as? JsonObject } ?: return@use null
                    if ("error" in root) null else root[entity] as? JsonObject
                }
            }.getOrNull()
        }

    private fun JsonObject.str(k: String): String? =
        (this[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }

    companion object {
        /** Quita HTML y el pie "Read more on Last.fm" / licencia CC. */
        fun cleanLastFmText(raw: String): String = raw
            .replace(Regex("<a [^>]*>.*?</a>\\.?", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("User-contributed text is available.*$", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("<[^>]+>"), "")
            .replace("&quot;", "\"").replace("&amp;", "&").replace("&#39;", "'")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }
}
