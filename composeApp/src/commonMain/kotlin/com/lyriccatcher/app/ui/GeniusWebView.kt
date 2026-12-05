package com.lyriccatcher.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun GeniusWebView(
    url: String,
    onUrlChange: (String) -> Unit,
    onLyricsExtracted: (title: String, artist: String, lyrics: String, url: String) -> Unit,
    onCopyLyricsDirectly: (text: String, message: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
)
