package com.lyriccatcher.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.lyriccatcher.app.ui.LyricCatcherScreen
import com.lyriccatcher.app.ui.LyricCatcherTheme
import com.lyriccatcher.app.ui.LyricCatcherViewModel

@Composable
fun App(sharedText: String? = null) {
    val viewModel = remember { LyricCatcherViewModel() }

    LaunchedEffect(sharedText) {
        if (!sharedText.isNullOrBlank()) {
            viewModel.handleIncomingSharedText(sharedText)
        }
    }

    LyricCatcherTheme {
        LyricCatcherScreen(viewModel = viewModel)
    }
}
