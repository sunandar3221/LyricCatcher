package com.lyriccatcher.app.ui

import androidx.compose.runtime.Composable

@Composable
expect fun rememberLrcSaver(): (fileName: String, content: String) -> Result<String>
