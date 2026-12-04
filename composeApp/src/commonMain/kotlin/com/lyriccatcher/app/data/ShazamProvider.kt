package com.lyriccatcher.app.data

import com.lyriccatcher.app.model.LyricResult
import com.lyriccatcher.app.model.LyricSource
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ShazamProvider(
    private val client: HttpClient,
) : LyricsProvider {
    override val source: LyricSource = LyricSource.SHAZAM

    override suspend fun search(query: String): List<LyricResult> = runCatching {
        val encoded = HtmlUtils.encodeUrlComponent(query)
        val searchUrl =
            "https://www.shazam.com/services/search/v4/en-US/US/web/search?term=$encoded&numResults=5&offset=0&types=songs"
        val raw = client.get(searchUrl).bodyAsText()
        val root = sharedJson.parseToJsonElement(raw).jsonObject
        val hits = root["results"]?.jsonObject
            ?.get("songs")?.jsonObject
            ?.get("hits")?.jsonArray
            ?: return emptyList()

        val keys = hits.mapNotNull { hit ->
            hit.jsonObject["track"]?.jsonObject?.get("key")?.jsonPrimitive?.content
        }.distinct().take(4)

        coroutineScope {
            keys.map { key ->
                async { fetchByTrackKey(key, "https://www.shazam.com/song/$key") }
            }.awaitAll().filterNotNull()
        }
    }.getOrDefault(emptyList())

    suspend fun fetchByTrackKey(trackKey: String, url: String? = null): LyricResult? = runCatching {
        val discoveryUrl = "https://www.shazam.com/discovery/v5/en-US/US/web/-/track/$trackKey"
        val raw = client.get(discoveryUrl).bodyAsText()
        val root = sharedJson.parseToJsonElement(raw).jsonObject

        val title = root["title"]?.jsonPrimitive?.content ?: return null
        val artist = root["subtitle"]?.jsonPrimitive?.content ?: "Unknown"
        val sections: JsonArray = root["sections"]?.jsonArray ?: return null

        val lyricsSection = sections.firstOrNull { section ->
            section.jsonObject["type"]?.jsonPrimitive?.content == "LYRICS"
        }?.jsonObject ?: return null

        val lines = lyricsSection["text"]?.jsonArray
            ?.mapNotNull { it.jsonPrimitive.content }
            ?: return null

        val lyrics = lines.joinToString("\n").trim()
        if (lyrics.isBlank()) return null

        LyricResult(
            id = "shazam-$trackKey",
            title = title,
            artist = artist,
            source = LyricSource.SHAZAM,
            sourceUrl = url ?: root["url"]?.jsonPrimitive?.content ?: "https://www.shazam.com/song/$trackKey",
            plainLyrics = lyrics,
        )
    }.getOrNull()
}
