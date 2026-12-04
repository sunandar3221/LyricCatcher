package com.lyriccatcher.app.data

import com.lyriccatcher.app.model.LyricResult
import com.lyriccatcher.app.model.LyricSource
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class LyricsOvhProvider(
    private val client: HttpClient,
) : LyricsProvider {
    override val source: LyricSource = LyricSource.LYRICS_OVH

    override suspend fun search(query: String): List<LyricResult> = runCatching {
        val parts = when {
            query.contains(" - ") -> query.split(" - ", limit = 2)
            query.contains(" – ") -> query.split(" – ", limit = 2)
            else -> return emptyList()
        }
        val artist = parts[0].trim()
        val title = parts[1].trim()
        if (artist.isBlank() || title.isBlank()) return emptyList()

        val url = "https://api.lyrics.ovh/v1/${HtmlUtils.encodeUrlComponent(artist)}/${HtmlUtils.encodeUrlComponent(title)}"
        val raw = client.get(url).bodyAsText()
        val json = sharedJson.parseToJsonElement(raw).jsonObject
        val lyrics = json["lyrics"]?.jsonPrimitive?.content?.trim() ?: return emptyList()
        if (lyrics.isBlank()) return emptyList()

        listOf(
            LyricResult(
                id = "ovh-${artist.hashCode()}-${title.hashCode()}",
                title = title,
                artist = artist,
                source = LyricSource.LYRICS_OVH,
                sourceUrl = "https://lyrics.ovh",
                plainLyrics = lyrics,
            ),
        )
    }.getOrDefault(emptyList())
}
