package com.lyriccatcher.app.data

import com.lyriccatcher.app.model.LyricResult
import com.lyriccatcher.app.model.LyricSource
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class GeniusProvider(
    private val client: HttpClient,
) : LyricsProvider {
    override val source: LyricSource = LyricSource.GENIUS

    private val titleRegex = Regex("""<title>([^<]+)</title>""", RegexOption.IGNORE_CASE)

    override suspend fun search(query: String): List<LyricResult> = runCatching {
        val encoded = HtmlUtils.encodeUrlComponent(query)
        val raw = client.get("https://genius.com/api/search/multi?q=$encoded").bodyAsText()
        val root = sharedJson.parseToJsonElement(raw).jsonObject
        val sections = root["response"]?.jsonObject?.get("sections")?.jsonArray ?: return emptyList()

        val songUrls = mutableListOf<Triple<String, String, String>>()
        val seenUrls = mutableSetOf<String>()
        for (section in sections) {
            val secObj = section.jsonObject
            val secType = secObj["type"]?.jsonPrimitive?.content
            if (secType != "song" && secType != "top_hit") continue
            val hits = secObj["hits"]?.jsonArray ?: continue
            for (hit in hits) {
                val hitObj = hit.jsonObject
                if (secType == "top_hit" && hitObj["type"]?.jsonPrimitive?.content != "song") continue
                val result = hitObj["result"]?.jsonObject ?: continue
                val url = result["url"]?.jsonPrimitive?.content ?: continue
                if (!seenUrls.add(url)) continue
                val title = result["title"]?.jsonPrimitive?.content ?: "Unknown"
                val artist = result["primary_artist"]?.jsonObject
                    ?.get("name")?.jsonPrimitive?.content ?: "Unknown"
                songUrls.add(Triple(url, title, artist))
                if (songUrls.size >= 5) break
            }
            if (songUrls.size >= 5) break
        }

        coroutineScope {
            songUrls.map { (url, title, artist) ->
                async { fetchByUrl(url, title, artist) }
            }.awaitAll().filterNotNull()
        }
    }.getOrDefault(emptyList())

    suspend fun fetchByUrl(
        url: String,
        fallbackTitle: String? = null,
        fallbackArtist: String? = null,
    ): LyricResult? = runCatching {
        val response = client.get(url)
        if (!response.status.isSuccess()) return null
        val html = response.bodyAsText()
        val containers = HtmlUtils.extractDivsByAttribute(html, """data-lyrics-container="true"""")
            .map { HtmlUtils.htmlToPlainText(it) }
            .filter { it.isNotBlank() }

        val lyrics = LyricsCleaner.clean(containers.joinToString("\n\n"))
        if (lyrics.isBlank()) return null

        val pageTitle = titleRegex.find(html)?.groupValues?.get(1)
            ?.let { HtmlUtils.decodeEntities(it) }
            ?.replace(" Lyrics | Genius Lyrics", "")
            ?.trim()

        val parsedArtist = fallbackArtist ?: pageTitle?.substringBefore(" – ")?.takeIf { it != pageTitle } ?: "Genius"
        val parsedTitle = fallbackTitle ?: pageTitle?.substringAfter(" – ")?.trim() ?: "Lirik Genius"

        LyricResult(
            id = "genius-${url.hashCode()}",
            title = parsedTitle,
            artist = parsedArtist,
            source = LyricSource.GENIUS,
            sourceUrl = url,
            plainLyrics = lyrics,
        )
    }.getOrNull()
}
