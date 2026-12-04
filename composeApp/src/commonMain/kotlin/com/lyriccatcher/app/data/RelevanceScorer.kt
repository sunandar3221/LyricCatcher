package com.lyriccatcher.app.data

import com.lyriccatcher.app.model.LyricResult

object RelevanceScorer {
    fun rankAndFilter(query: String, results: List<LyricResult>): List<LyricResult> {
        return results
            .filter { it.plainLyrics.isNotBlank() }
            .map { result -> result to scoreMatch(query, result) }
            .filter { (_, score) -> score > 0 }
            .sortedByDescending { (_, score) -> score }
            .map { (result, _) -> result }
            .distinctBy {
                "${it.source.name}-${normalize(it.title)}-${normalize(it.artist)}-${it.album?.lowercase().orEmpty()}"
            }
    }

    fun scoreMatch(query: String, result: LyricResult): Int {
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

    fun normalize(text: String): String =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
