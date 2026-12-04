package com.lyriccatcher.app.data

import com.lyriccatcher.app.model.LyricResult
import com.lyriccatcher.app.model.LyricSource
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.serialization.Serializable

class LrcLibProvider(
    private val client: HttpClient,
) : LyricsProvider {
    override val source: LyricSource = LyricSource.LRCLIB

    override suspend fun search(query: String): List<LyricResult> = runCatching {
        val encoded = HtmlUtils.encodeUrlComponent(query)
        val items: List<LrcLibItem> = client.get("https://lrclib.net/api/search?q=$encoded").body()
        items.mapNotNull { item ->
            val plain = item.plainLyrics?.trim().orEmpty()
            val synced = item.syncedLyrics?.trim()?.takeIf { it.isNotBlank() }
            if (plain.isBlank() && synced == null) return@mapNotNull null
            LyricResult(
                id = "lrclib-${item.id}",
                title = item.trackName.ifBlank { query },
                artist = item.artistName.ifBlank { "Unknown" },
                album = item.albumName?.takeIf { it.isNotBlank() },
                source = LyricSource.LRCLIB,
                sourceUrl = "https://lrclib.net",
                plainLyrics = plain.ifBlank { stripLrcTimestamps(synced.orEmpty()) },
                syncedLyrics = synced,
                durationSeconds = item.duration?.toInt(),
            )
        }.take(10)
    }.getOrDefault(emptyList())

    private fun stripLrcTimestamps(lrc: String): String =
        lrc.lines()
            .joinToString("\n") { it.replace(Regex("\\[\\d{2}:\\d{2}\\.\\d{2,3}]"), "").trim() }
            .trim()
}

@Serializable
private data class LrcLibItem(
    val id: Long = 0,
    val trackName: String = "",
    val artistName: String = "",
    val albumName: String? = null,
    val duration: Double? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
)
