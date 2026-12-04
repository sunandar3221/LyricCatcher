package com.lyriccatcher.app.data

import com.lyriccatcher.app.model.LyricResult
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

class UrlLyricsExtractor(
    private val client: HttpClient,
    private val shazamProvider: ShazamProvider,
    private val geniusProvider: GeniusProvider,
    private val lrcLibProvider: LrcLibProvider,
    private val lyricsOvhProvider: LyricsOvhProvider,
) {
    private val urlRegex = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val shazamIdRegex = Regex(
        """shazam\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?(?:song|track)/(\d+)""",
        RegexOption.IGNORE_CASE,
    )
    private val shazamSlugRegex = Regex(
        """shazam\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?(?:song|track)/\d+/([^/?#]+)""",
        RegexOption.IGNORE_CASE,
    )
    private val geniusPathRegex = Regex(
        """genius\.com/([^/?#]+)(?:[/?#]|$)""",
        RegexOption.IGNORE_CASE,
    )

    private val ogTitleRegex1 = Regex(
        """<meta[^>]+(?:property|name)=["'](?:og:title|twitter:title)["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val ogTitleRegex2 = Regex(
        """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["'](?:og:title|twitter:title)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val htmlTitleRegex = Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE)

    private val invalidTitles = listOf(
        "just a moment",
        "attention required",
        "access denied",
        "cloudflare",
        "403",
        "404",
        "not found",
        "verify",
        "captcha",
        "robot",
        "shazam",
        "genius",
        "musixmatch",
        "spotify",
        "youtube",
        "apple music",
        "sign in",
        "log in",
    )

    fun extractUrl(input: String): String? {
        val raw = urlRegex.find(input)?.value ?: return null
        return raw.trimEnd('.', ',', ')', ']', ';', '!', '?')
    }

    fun isUrl(input: String): Boolean = extractUrl(input) != null

    suspend fun extract(input: String): List<LyricResult> {
        val cleanUrl = extractUrl(input) ?: return emptyList()

        if (cleanUrl.contains("shazam.com", ignoreCase = true)) {
            val trackId = shazamIdRegex.find(cleanUrl)?.groupValues?.get(1)
            if (trackId != null) {
                shazamProvider.fetchByTrackKey(trackId, cleanUrl)?.let { return listOf(it) }
            }
        }

        if (cleanUrl.contains("genius.com", ignoreCase = true)) {
            geniusProvider.fetchByUrl(cleanUrl)?.let { return listOf(it) }
        }

        val rawQuery = resolveBestQuery(input, cleanUrl) ?: return emptyList()
        val canonicalPair = resolveViaItunesSearch(rawQuery)
        val searchQuery = canonicalPair?.let { "${it.first} ${it.second}" } ?: rawQuery

        val combined = coroutineScope {
            val tasks = mutableListOf(
                async { lrcLibProvider.search(searchQuery) },
                async { shazamProvider.search(searchQuery) },
                async { geniusProvider.search(searchQuery) },
            )
            if (canonicalPair != null) {
                tasks.add(async { lyricsOvhProvider.search("${canonicalPair.first} - ${canonicalPair.second}") })
            }
            tasks.awaitAll().flatten()
        }

        return RelevanceScorer.rankAndFilter(searchQuery, combined)
            .map { it.copy(sourceUrl = it.sourceUrl ?: cleanUrl) }
    }

    private suspend fun resolveBestQuery(rawInput: String, cleanUrl: String): String? {
        if (cleanUrl.contains("shazam.com", ignoreCase = true)) {
            val trackId = shazamIdRegex.find(cleanUrl)?.groupValues?.get(1)
            if (trackId != null) {
                resolveViaItunesLookup(trackId)?.let { return it }
            }
        }
        fetchOEmbedTitle(cleanUrl)?.let { return it }
        fetchHtmlTitle(cleanUrl)?.let { return it }
        extractQueryFromUrlSlug(cleanUrl)?.let { return it }
        extractQueryFromShareText(rawInput, cleanUrl)?.let { return it }
        return null
    }

    private suspend fun resolveViaItunesLookup(trackId: String): String? = runCatching {
        val response = client.get("https://itunes.apple.com/lookup?id=$trackId")
        if (!response.status.isSuccess()) return null
        val root = sharedJson.parseToJsonElement(response.bodyAsText()).jsonObject
        val first = root["results"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
        val artist = first["artistName"]?.jsonPrimitive?.content ?: return null
        val track = first["trackName"]?.jsonPrimitive?.content ?: return null
        "$artist $track".trim()
    }.getOrNull()

    private suspend fun resolveViaItunesSearch(rawQuery: String): Pair<String, String>? = runCatching {
        val encoded = HtmlUtils.encodeUrlComponent(rawQuery)
        val response = client.get("https://itunes.apple.com/search?term=$encoded&entity=song&limit=3")
        if (!response.status.isSuccess()) return null
        val root = sharedJson.parseToJsonElement(response.bodyAsText()).jsonObject
        val results = root["results"]?.jsonArray ?: return null
        val first = results.firstOrNull()?.jsonObject ?: return null
        val artist = first["artistName"]?.jsonPrimitive?.content ?: return null
        val track = first["trackName"]?.jsonPrimitive?.content ?: return null
        artist to track
    }.getOrNull()

    private suspend fun fetchOEmbedTitle(url: String): String? = runCatching {
        val oembedUrl = when {
            url.contains("open.spotify.com", ignoreCase = true) ->
                "https://open.spotify.com/oembed?url=${HtmlUtils.encodeUrlComponent(url)}"
            url.contains("youtube.com", ignoreCase = true) || url.contains("youtu.be", ignoreCase = true) ->
                "https://www.youtube.com/oembed?url=${HtmlUtils.encodeUrlComponent(url)}&format=json"
            else -> return null
        }
        val response = client.get(oembedUrl)
        if (!response.status.isSuccess()) return null
        val json = sharedJson.parseToJsonElement(response.bodyAsText()).jsonObject
        val title = json["title"]?.jsonPrimitive?.content ?: return null
        val author = json["author_name"]?.jsonPrimitive?.content
        val combined = if (!author.isNullOrBlank() && !title.contains(author, ignoreCase = true)) {
            "$title $author"
        } else {
            title
        }
        cleanMusicTitle(combined)
    }.getOrNull()

    private suspend fun fetchHtmlTitle(url: String): String? = runCatching {
        val response = client.get(url)
        if (!response.status.isSuccess()) return null
        val html = response.bodyAsText()
        val rawTitle = ogTitleRegex1.find(html)?.groupValues?.get(1)
            ?: ogTitleRegex2.find(html)?.groupValues?.get(1)
            ?: htmlTitleRegex.find(html)?.groupValues?.get(1)
            ?: return null
        cleanMusicTitle(HtmlUtils.decodeEntities(rawTitle))
    }.getOrNull()

    private fun extractQueryFromUrlSlug(url: String): String? {
        if (url.contains("genius.com", ignoreCase = true)) {
            geniusPathRegex.find(url)?.groupValues?.get(1)?.let { slug ->
                val cleaned = slug
                    .replace(Regex("""^Genius-[^-]+-translations-""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""-(?:english|indonesia|indonesian)-translations?$""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""-(?:lyrics|annotated|romanized)$""", RegexOption.IGNORE_CASE), "")
                    .replace('-', ' ')
                    .replace(Regex("""\s+"""), " ")
                    .trim()
                if (cleaned.length >= 3) return cleaned
            }
        }
        shazamSlugRegex.find(url)?.groupValues?.get(1)?.let { slug ->
            val cleaned = slug.replace('-', ' ').trim()
            if (cleaned.length >= 3) return cleaned
        }
        return null
    }

    private fun extractQueryFromShareText(rawInput: String, cleanUrl: String): String? {
        val withoutUrl = rawInput.replace(cleanUrl, " ")
            .replace(Regex("""I used Shazam to discover\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+by\s+""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s+on\s+(Shazam|Spotify|Apple Music|YouTube).*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return withoutUrl.takeIf { it.length >= 3 }
    }

    private fun cleanMusicTitle(raw: String): String? {
        val cleaned = raw
            .replace(Regex(""":\s*Song Lyrics.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\|\s*Shazam.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*Lyrics\s*\|\s*Genius.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\|\s*Genius.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*-\s*song and lyrics by\s*""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s*\|\s*Spotify.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\(Official[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\[Official[^]]*]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\(Lyric[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\(Audio\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*[-|•]\s*(YouTube|AZLyrics|Musixmatch|Lyrics).*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (cleaned.length < 2) return null
        val lower = cleaned.lowercase()
        if (invalidTitles.any { lower == it || lower.contains(it) }) return null
        return cleaned
    }
}
