package com.lyriccatcher.app.model

enum class LyricSource(val displayName: String) {
    ALL("Semua"),
    SHAZAM("Shazam"),
    GENIUS("Genius"),
    LRCLIB("LRCLIB"),
    LYRICS_OVH("Lyrics.ovh"),
    WEB_URL("URL Web"),
}

data class LyricResult(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val source: LyricSource,
    val sourceUrl: String? = null,
    val plainLyrics: String,
    val syncedLyrics: String? = null,
    val durationSeconds: Int? = null,
)

data class SearchState(
    val query: String = "",
    val selectedSource: LyricSource = LyricSource.ALL,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val results: List<LyricResult> = emptyList(),
    val selectedResult: LyricResult? = null,
    val history: List<LyricResult> = emptyList(),
    val showSyncedLyrics: Boolean = false,
    val includeHeaderOnCopy: Boolean = true,
    val selectionMode: Boolean = false,
    val selectedLines: Set<Int> = emptySet(),
    val isWebViewMode: Boolean = false,
    val webViewUrl: String = "https://genius.com",
)
