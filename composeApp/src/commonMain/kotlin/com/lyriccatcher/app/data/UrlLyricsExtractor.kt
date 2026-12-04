package com.lyriccatcher.app.data

import com.lyriccatcher.app.model.LyricResult
import com.lyriccatcher.app.model.LyricSource
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText

class UrlLyricsExtractor(
    private val client: HttpClient,
    private val shazamProvider: ShazamProvider,
    private val geniusProvider: GeniusProvider,
    private val lrcLibProvider: LrcLibProvider,
) {
    private val shazamIdRegex = Regex("""shazam\.com/(?:[a-z]{2}/)?(?:song|track)/(\d+)""", RegexOption.IGNORE_CASE)
    private val ogTitleRegex = Regex(
        """<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val htmlTitleRegex = Regex("""<title>([^<]+)</title>""", RegexOption.IGNORE_CASE)

    fun isUrl(input: String): Boolean {
        val trimmed = input.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    suspend fun extract(url: String): List<LyricResult> {
        val cleanUrl = url.trim()
        if (cleanUrl.contains("shazam.com", ignoreCase = true)) {
            val trackId = shazamIdRegex.find(cleanUrl)?.groupValues?.get(1)
            if (trackId != null) {
                shazamProvider.fetchByTrackKey(trackId, cleanUrl)?.let { return listOf(it) }
            }
        }

        if (cleanUrl.contains("genius.com", ignoreCase = true)) {
            geniusProvider.fetchByUrl(cleanUrl)?.let { return listOf(it) }
        }

        // Fallback: fetch page title / og:title and search across providers
        val pageTitle = runCatching {
            val html = client.get(cleanUrl).bodyAsText()
            val og = ogTitleRegex.find(html)?.groupValues?.get(1)
            val title = htmlTitleRegex.find(html)?.groupValues?.get(1)
            HtmlUtils.decodeEntities((og ?: title).orEmpty())
                .replace(Regex("""\s*[-|•]\s*(Shazam|Genius|AZLyrics|Musixmatch|Lyrics).*$""", RegexOption.IGNORE_CASE), "")
                .trim()
        }.getOrNull().orEmpty()

        if (pageTitle.isBlank()) return emptyList()

        val lrcResults = lrcLibProvider.search(pageTitle)
        if (lrcResults.isNotEmpty()) {
            return lrcResults.map { it.copy(source = LyricSource.WEB_URL, sourceUrl = cleanUrl) }
        }
        return geniusProvider.search(pageTitle)
            .map { it.copy(source = LyricSource.WEB_URL, sourceUrl = cleanUrl) }
    }
}
