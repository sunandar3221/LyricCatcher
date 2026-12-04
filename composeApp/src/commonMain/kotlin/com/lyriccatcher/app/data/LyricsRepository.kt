package com.lyriccatcher.app.data

import com.lyriccatcher.app.model.LyricResult
import com.lyriccatcher.app.model.LyricSource
import io.ktor.client.HttpClient
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class LyricsRepository(
    client: HttpClient = createHttpClient(),
) {
    private val shazamProvider = ShazamProvider(client)
    private val geniusProvider = GeniusProvider(client)
    private val lrcLibProvider = LrcLibProvider(client)
    private val lyricsOvhProvider = LyricsOvhProvider(client)
    private val urlExtractor = UrlLyricsExtractor(client, shazamProvider, geniusProvider, lrcLibProvider)

    suspend fun search(query: String, source: LyricSource): List<LyricResult> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return emptyList()

        if (urlExtractor.isUrl(trimmed)) {
            return urlExtractor.extract(trimmed)
        }

        val activeProviders: List<LyricsProvider> = when (source) {
            LyricSource.ALL -> listOf(shazamProvider, geniusProvider, lrcLibProvider, lyricsOvhProvider)
            LyricSource.SHAZAM -> listOf(shazamProvider)
            LyricSource.GENIUS -> listOf(geniusProvider)
            LyricSource.LRCLIB -> listOf(lrcLibProvider)
            LyricSource.LYRICS_OVH -> listOf(lyricsOvhProvider)
            LyricSource.WEB_URL -> return urlExtractor.extract(trimmed)
        }

        val allResults = coroutineScope {
            activeProviders.map { provider ->
                async { provider.search(trimmed) }
            }.awaitAll().flatten()
        }

        return allResults
            .filter { it.plainLyrics.isNotBlank() }
            .distinctBy { "${it.source.name}-${it.title.lowercase()}-${it.artist.lowercase()}" }
    }
}
