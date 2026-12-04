package com.lyriccatcher.app.data

import com.lyriccatcher.app.model.LyricResult
import com.lyriccatcher.app.model.LyricSource

interface LyricsProvider {
    val source: LyricSource
    suspend fun search(query: String): List<LyricResult>
}
