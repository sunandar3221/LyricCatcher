package com.lyriccatcher.app.ui

import com.lyriccatcher.app.data.HtmlUtils
import com.lyriccatcher.app.data.LyricsCleaner
import com.lyriccatcher.app.data.LyricsRepository
import com.lyriccatcher.app.model.LyricResult
import com.lyriccatcher.app.model.LyricSource
import com.lyriccatcher.app.model.SearchState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LyricCatcherViewModel(
    private val repository: LyricsRepository = LyricsRepository(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private var searchJob: Job? = null

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query, errorMessage = null) }
    }

    fun onSourceSelect(source: LyricSource) {
        _state.update { it.copy(selectedSource = source) }
        if (_state.value.query.isNotBlank()) {
            search()
        }
    }

    fun handleIncomingSharedText(text: String) {
        val cleaned = text.trim()
        if (cleaned.isBlank()) return
        _state.update { it.copy(query = cleaned, errorMessage = null) }
        search()
    }

    fun search() {
        val query = _state.value.query.trim()
        if (query.isBlank()) {
            _state.update { it.copy(errorMessage = "Masukkan judul lagu, nama artis, atau tempel URL Shazam/Genius.") }
            return
        }

        searchJob?.cancel()
        searchJob = scope.launch {
            _state.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    selectionMode = false,
                    selectedLines = emptySet(),
                )
            }
            try {
                val results = repository.search(query, _state.value.selectedSource)
                if (results.isEmpty()) {
                    val urlMatch = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
                        .find(query)?.value
                        ?.trimEnd('.', ',', ')', ']', ';', '!', '?')
                    if (urlMatch != null) {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                results = emptyList(),
                                selectedResult = null,
                            )
                        }
                        openWebView(urlMatch)
                    } else {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                results = emptyList(),
                                selectedResult = null,
                                errorMessage = "Lirik tidak ditemukan. Coba kata kunci lain atau ganti sumber.",
                            )
                        }
                    }
                } else if (results.size == 1) {
                    val only = results.first()
                    _state.update { current ->
                        val updatedHistory = (listOf(only) + current.history)
                            .distinctBy { it.id }
                            .take(10)
                        current.copy(
                            isLoading = false,
                            results = results,
                            selectedResult = only,
                            history = updatedHistory,
                            showSyncedLyrics = false,
                        )
                    }
                } else {
                    _state.update { current ->
                        current.copy(
                            isLoading = false,
                            results = results,
                            selectedResult = null,
                            showSyncedLyrics = false,
                        )
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Gagal mengambil lirik: ${e.message ?: "Kesalahan jaringan"}",
                    )
                }
            }
        }
    }

    fun selectResult(result: LyricResult) {
        _state.update { current ->
            val updatedHistory = (listOf(result) + current.history)
                .distinctBy { it.id }
                .take(10)
            current.copy(
                selectedResult = result,
                history = updatedHistory,
                selectionMode = false,
                selectedLines = emptySet(),
                showSyncedLyrics = false,
            )
        }
    }

    fun clearSelectedResult() {
        _state.update {
            it.copy(
                selectedResult = null,
                selectionMode = false,
                selectedLines = emptySet(),
            )
        }
    }

    fun toggleShowSyncedLyrics() {
        _state.update {
            it.copy(
                showSyncedLyrics = !it.showSyncedLyrics,
                selectionMode = false,
                selectedLines = emptySet(),
            )
        }
    }

    fun toggleIncludeHeaderOnCopy() {
        _state.update { it.copy(includeHeaderOnCopy = !it.includeHeaderOnCopy) }
    }

    fun toggleSelectionMode() {
        _state.update {
            it.copy(
                selectionMode = !it.selectionMode,
                selectedLines = emptySet(),
            )
        }
    }

    fun toggleLineSelection(index: Int) {
        _state.update { current ->
            val next = current.selectedLines.toMutableSet()
            if (!next.add(index)) next.remove(index)
            current.copy(selectedLines = next)
        }
    }

    fun selectAllLines() {
        val lines = currentDisplayLines()
        _state.update { it.copy(selectedLines = lines.indices.toSet()) }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedLines = emptySet()) }
    }

    fun openWebView(url: String? = null) {
        val currentQuery = _state.value.query.trim()
        val urlMatch = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE).find(currentQuery)?.value
        val targetUrl = when {
            !url.isNullOrBlank() -> url.trim()
            urlMatch != null -> urlMatch.trimEnd('.', ',', ')', ']', ';', '!', '?')
            currentQuery.isNotBlank() -> "https://genius.com/search?q=${HtmlUtils.encodeUrlComponent(currentQuery)}"
            else -> "https://genius.com"
        }
        _state.update {
            it.copy(
                isWebViewMode = true,
                webViewUrl = targetUrl,
                errorMessage = null,
            )
        }
    }

    fun closeWebView() {
        _state.update { it.copy(isWebViewMode = false) }
    }

    fun onWebViewUrlChanged(url: String) {
        _state.update { it.copy(webViewUrl = url) }
    }

    fun onWebViewLyricsCaptured(title: String, artist: String, lyrics: String, url: String) {
        val cleanLyrics = LyricsCleaner.clean(lyrics)
        if (cleanLyrics.isBlank()) return
        val detectedSource = if (url.contains("shazam.com", ignoreCase = true)) {
            LyricSource.SHAZAM
        } else {
            LyricSource.GENIUS
        }
        val result = LyricResult(
            id = "${detectedSource.name.lowercase()}-webview-${url.hashCode()}",
            title = title.ifBlank { "Lirik ${detectedSource.displayName}" },
            artist = artist.ifBlank { detectedSource.displayName },
            source = detectedSource,
            sourceUrl = url,
            plainLyrics = cleanLyrics,
        )
        _state.update { current ->
            val updatedHistory = (listOf(result) + current.history)
                .distinctBy { it.id }
                .take(10)
            current.copy(
                selectedResult = result,
                history = updatedHistory,
                isWebViewMode = false,
                selectionMode = false,
                selectedLines = emptySet(),
                showSyncedLyrics = false,
                errorMessage = null,
            )
        }
    }

    fun currentDisplayLines(): List<String> {
        val result = _state.value.selectedResult ?: return emptyList()
        val raw = if (_state.value.showSyncedLyrics && !result.syncedLyrics.isNullOrBlank()) {
            result.syncedLyrics
        } else {
            LyricsCleaner.clean(result.plainLyrics)
        }
        return raw.lines()
    }

    fun buildCopyText(onlySelected: Boolean): String {
        val current = _state.value
        val result = current.selectedResult ?: return ""
        val lines = currentDisplayLines()
        val body = if (onlySelected && current.selectedLines.isNotEmpty()) {
            current.selectedLines.sorted().mapNotNull { idx -> lines.getOrNull(idx) }.joinToString("\n")
        } else {
            lines.joinToString("\n")
        }
        return if (current.includeHeaderOnCopy) {
            "${result.title} - ${result.artist}\n\n$body"
        } else {
            body
        }
    }

    fun buildLrcFileName(result: LyricResult): String {
        val raw = "${result.artist} - ${result.title}"
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifBlank { "lyrics" }
        return "$raw.lrc"
    }

    fun buildLrcContent(result: LyricResult): Pair<String, Boolean> {
        val header = buildList {
            add("[ti:${result.title}]")
            add("[ar:${result.artist}]")
            result.album?.takeIf { it.isNotBlank() }?.let { add("[al:$it]") }
            add("[by:LyricCatcher]")
        }.joinToString("\n")

        val synced = result.syncedLyrics?.trim()
        return if (!synced.isNullOrBlank()) {
            "$header\n\n$synced\n" to true
        } else {
            val plain = LyricsCleaner.clean(result.plainLyrics)
            "$header\n\n$plain\n" to false
        }
    }
}
