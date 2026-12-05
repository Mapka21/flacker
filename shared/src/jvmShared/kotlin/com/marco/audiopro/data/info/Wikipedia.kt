package com.marco.audiopro.data.info

import com.marco.audiopro.data.subsonic.SubsonicJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** Resuelve exclusivamente artículos enlazados desde la ficha de MusicBrainz. */
class Wikipedia(private val http: OkHttpClient) {
    suspend fun summary(links: List<String>): Pair<String, String>? = withContext(Dispatchers.IO) {
        val urls = links.mapNotNull { it.toHttpUrlOrNull() }
        val titles = mutableMapOf<String, String>()
        for (url in urls) {
            if (url.host.endsWith(".wikipedia.org") && url.pathSegments.firstOrNull() == "wiki") {
                val title = url.pathSegments.drop(1).joinToString("/")
                if (title.isNotBlank()) titles[url.host.substringBefore('.')] = title
            }
        }
        val directEs = titles["es"]
        directEs?.let { summary("es", it) }?.let { return@withContext it }

        val item = urls.firstOrNull { it.host in setOf("www.wikidata.org", "wikidata.org") }
            ?.pathSegments?.lastOrNull()?.takeIf { it.matches(Regex("Q[1-9][0-9]*")) }
        if (item != null) {
            val url = "https://www.wikidata.org/w/api.php".toHttpUrl().newBuilder()
                .addQueryParameter("action", "wbgetentities").addQueryParameter("ids", item)
                .addQueryParameter("props", "sitelinks").addQueryParameter("sitefilter", "eswiki|enwiki")
                .addQueryParameter("format", "json").build()
            val sites = get(url)?.obj("entities")?.obj(item)?.obj("sitelinks")
            for (lang in listOf("es", "en")) sites?.obj("${lang}wiki")?.str("title")?.let { titles[lang] = it }
        } else if (directEs == null || titles["en"] == null) {
            // Algunas fichas antiguas enlazan sólo una Wikipedia. Sus interwikis identifican el mismo artículo.
            val origin = titles.entries.firstOrNull()
            if (origin != null && origin.key.matches(Regex("[a-z-]+"))) {
                val url = "https://${origin.key}.wikipedia.org/w/api.php".toHttpUrl().newBuilder()
                    .addQueryParameter("action", "query").addQueryParameter("prop", "langlinks")
                    .addQueryParameter("lllimit", "500").addQueryParameter("redirects", "1")
                    .addQueryParameter("titles", origin.value).addQueryParameter("format", "json").build()
                val page = get(url)?.obj("query")?.obj("pages")?.values?.firstOrNull() as? JsonObject
                (page?.get("langlinks") as? JsonArray)?.filterIsInstance<JsonObject>()?.forEach { link ->
                    val lang = link.str("lang")
                    if (lang != null) link.str("*")?.let { titles[lang] = it }
                }
            }
        }
        titles["es"]?.takeUnless { it == directEs }?.let { summary("es", it) }
            ?: titles["en"]?.let { summary("en", it) }
    }

    private fun summary(lang: String, title: String): Pair<String, String>? {
        val wiki = "https://$lang.wikipedia.org".toHttpUrl()
        val slug = title.replace(' ', '_')
        val url = wiki.newBuilder().addPathSegments("api/rest_v1/page/summary").addPathSegment(slug).build()
        val page = get(url) ?: return null
        if (page.str("type") == "disambiguation") return null
        val text = page.str("extract")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val article = page.obj("content_urls")?.obj("desktop")?.str("page")
            ?: wiki.newBuilder().addPathSegment("wiki").addPathSegment(slug).build().toString()
        return text to article
    }

    private fun get(url: HttpUrl): JsonObject? = runCatching {
        val request = Request.Builder().url(url).header("User-Agent", "Flacker/2.11 (personal music player)").build()
        http.newCall(request).execute().use { r ->
            if (r.isSuccessful) r.body?.let { SubsonicJson.parseToJsonElement(it.string()) as? JsonObject } else null
        }
    }.getOrNull()

    private fun JsonObject.obj(name: String) = this[name] as? JsonObject
    private fun JsonObject.str(name: String) = (this[name] as? JsonPrimitive)?.contentOrNull
}
