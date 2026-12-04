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
            .map { result -> result to scoreMatch(trimmed, result) }
            .filter { (_, score) -> score > 0 }
            .sortedByDescending { (_, score) -> score }
            .map { (result, _) -> result }
            .distinctBy {
                "${it.source.name}-${normalize(it.title)}-${normalize(it.artist)}-${it.album?.lowercase().orEmpty()}"
            }
    }

    private fun scoreMatch(query: String, result: LyricResult): Int {
        val normQuery = normalize(query)
        if (normQuery.isBlank()) return 0

        val normTitle = normalize(result.title)
        val normArtist = normalize(result.artist)
        val combined = "$normTitle $normArtist".trim()
        val combinedRev = "$normArtist $normTitle".trim()

        var score = 0
        if (normTitle == normQuery) score += 100
        if (combined == normQuery || combinedRev == normQuery) score += 130
        if (normTitle.startsWith(normQuery) || normTitle.contains(normQuery)) score += 60

        val queryTokens = normQuery.split(" ").filter { it.isNotBlank() }.toSet()
        val titleTokens = normTitle.split(" ").filter { it.isNotBlank() }.toSet()
        val allTokens = combined.split(" ").filter { it.isNotBlank() }.toSet()

        if (queryTokens.isNotEmpty()) {
            if (allTokens.containsAll(queryTokens)) score += 50
            val matchedAll = queryTokens.count { it in allTokens }
            val matchedTitle = queryTokens.count { it in titleTokens }
            if (matchedAll > 0) {
                score += (matchedAll * 40) / queryTokens.size
                score += (matchedTitle * 20) / queryTokens.size
            }
        }
        return score
    }

    private fun normalize(text: String): String =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
