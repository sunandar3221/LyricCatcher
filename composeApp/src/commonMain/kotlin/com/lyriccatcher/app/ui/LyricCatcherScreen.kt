package com.lyriccatcher.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lyriccatcher.app.model.LyricResult
import com.lyriccatcher.app.model.LyricSource
import com.lyriccatcher.app.model.SearchState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricCatcherScreen(viewModel: LyricCatcherViewModel) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val saveLrc = rememberLrcSaver()

    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun copyToClipboard(text: String, message: String) {
        clipboard.setText(AnnotatedString(text))
        showMessage(message)
    }

    fun downloadCurrentLrc() {
        val result = state.selectedResult ?: return
        val fileName = viewModel.buildLrcFileName(result)
        val (content, isSynced) = viewModel.buildLrcContent(result)
        saveLrc(fileName, content)
            .onSuccess { path ->
                if (path.isNotBlank()) {
                    val label = if (isSynced) "File .lrc (sinkron)" else "File .lrc"
                    showMessage("$label tersimpan: $path")
                }
            }
            .onFailure { err ->
                showMessage("Gagal menyimpan .lrc: ${err.message ?: "Error"}")
            }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 800.dp

        PlatformBackHandler(enabled = !state.isWebViewMode && !isWideScreen && state.selectedResult != null) {
            if (state.selectionMode) {
                viewModel.toggleSelectionMode()
            } else {
                viewModel.clearSelectedResult()
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = AppIcons.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "LyricCatcher",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    navigationIcon = {
                        if (state.isWebViewMode) {
                            IconButton(onClick = { viewModel.closeWebView() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Kembali",
                                )
                            }
                        } else if (!isWideScreen && state.selectedResult != null) {
                            IconButton(onClick = { viewModel.clearSelectedResult() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Kembali",
                                )
                            }
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                if (state.isWebViewMode) viewModel.closeWebView() else viewModel.openWebView()
                            },
                        ) {
                            Text(if (state.isWebViewMode) "Mode Cari" else "WebView")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
        ) { innerPadding ->
            if (state.isWebViewMode) {
                GeniusWebView(
                    url = state.webViewUrl,
                    onUrlChange = viewModel::onWebViewUrlChanged,
                    onLyricsExtracted = viewModel::onWebViewLyricsCaptured,
                    onCopyLyricsDirectly = { text, message ->
                        if (text.isNotBlank()) {
                            copyToClipboard(text, message)
                        } else {
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(message)
                            }
                        }
                    },
                    onClose = viewModel::closeWebView,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            } else if (isWideScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    SearchPane(
                        state = state,
                        onQueryChange = viewModel::onQueryChange,
                        onSearch = viewModel::search,
                        onPaste = {
                            clipboard.getText()?.text?.let { pasted ->
                                viewModel.onQueryChange(pasted)
                                viewModel.search()
                            }
                        },
                        onSourceSelect = viewModel::onSourceSelect,
                        onSelectResult = viewModel::selectResult,
                        onOpenWebView = { viewModel.openWebView() },
                        modifier = Modifier
                            .width(380.dp)
                            .fillMaxHeight()
                            .padding(16.dp),
                    )
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp),
                    )
                    LyricsViewerPane(
                        state = state,
                        lines = viewModel.currentDisplayLines(),
                        onCopyAll = {
                            copyToClipboard(
                                viewModel.buildCopyText(onlySelected = false),
                                "Lirik berhasil disalin!",
                            )
                        },
                        onCopySelected = {
                            copyToClipboard(
                                viewModel.buildCopyText(onlySelected = true),
                                "${state.selectedLines.size} baris lirik disalin!",
                            )
                        },
                        onDownloadLrc = ::downloadCurrentLrc,
                        onToggleSelectionMode = viewModel::toggleSelectionMode,
                        onToggleLine = viewModel::toggleLineSelection,
                        onSelectAllLines = viewModel::selectAllLines,
                        onToggleHeader = viewModel::toggleIncludeHeaderOnCopy,
                        onToggleSynced = viewModel::toggleShowSyncedLyrics,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(16.dp),
                    )
                }
            } else {
                if (state.selectedResult == null) {
                    SearchPane(
                        state = state,
                        onQueryChange = viewModel::onQueryChange,
                        onSearch = viewModel::search,
                        onPaste = {
                            clipboard.getText()?.text?.let { pasted ->
                                viewModel.onQueryChange(pasted)
                                viewModel.search()
                            }
                        },
                        onSourceSelect = viewModel::onSourceSelect,
                        onSelectResult = viewModel::selectResult,
                        onOpenWebView = { viewModel.openWebView() },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                } else {
                    LyricsViewerPane(
                        state = state,
                        lines = viewModel.currentDisplayLines(),
                        onCopyAll = {
                            copyToClipboard(
                                viewModel.buildCopyText(onlySelected = false),
                                "Lirik berhasil disalin!",
                            )
                        },
                        onCopySelected = {
                            copyToClipboard(
                                viewModel.buildCopyText(onlySelected = true),
                                "${state.selectedLines.size} baris lirik disalin!",
                            )
                        },
                        onDownloadLrc = ::downloadCurrentLrc,
                        onToggleSelectionMode = viewModel::toggleSelectionMode,
                        onToggleLine = viewModel::toggleLineSelection,
                        onSelectAllLines = viewModel::selectAllLines,
                        onToggleHeader = viewModel::toggleIncludeHeaderOnCopy,
                        onToggleSynced = viewModel::toggleShowSyncedLyrics,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchPane(
    state: SearchState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onPaste: () -> Unit,
    onSourceSelect: (LyricSource) -> Unit,
    onSelectResult: (LyricResult) -> Unit,
    onOpenWebView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Judul lagu, artis, atau URL Shazam/Genius...") },
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = "Cari")
            },
            trailingIcon = {
                Row {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Hapus")
                        }
                    }
                    IconButton(onClick = onPaste) {
                        Icon(AppIcons.ContentPaste, contentDescription = "Tempel URL")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onSearch,
            enabled = !state.isLoading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Mencari lirik...")
            } else {
                Text("Cari Lirik")
            }
        }

        if (state.query.contains("http://", ignoreCase = true) ||
            state.query.contains("https://", ignoreCase = true)
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onOpenWebView,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Buka di WebView (Genius / Shazam)")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val sources = listOf(
                LyricSource.ALL,
                LyricSource.SHAZAM,
                LyricSource.GENIUS,
                LyricSource.LRCLIB,
                LyricSource.LYRICS_OVH,
            )
            sources.forEach { source ->
                FilterChip(
                    selected = state.selectedSource == source,
                    onClick = { onSourceSelect(source) },
                    label = { Text(source.displayName) },
                )
            }
        }

        state.errorMessage?.let { error ->
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val listToShow = if (state.results.isNotEmpty()) state.results else state.history
        val sectionTitle = if (state.results.isNotEmpty()) {
            "Hasil Pencarian (${state.results.size}) — Pilih lagu:"
        } else if (state.history.isNotEmpty()) {
            "Riwayat Terakhir"
        } else {
            ""
        }

        if (sectionTitle.isNotEmpty()) {
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(listToShow, key = { it.id }) { item ->
                val isSelected = state.selectedResult?.id == item.id
                Card(
                    onClick = { onSelectResult(item) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val metaParts = buildList {
                            add(item.artist)
                            item.album?.takeIf { it.isNotBlank() }?.let { add(it) }
                            item.durationSeconds?.let { sec ->
                                val m = sec / 60
                                val s = (sec % 60).toString().padStart(2, '0')
                                add("$m:$s")
                            }
                            add(item.source.displayName)
                            if (!item.syncedLyrics.isNullOrBlank()) add("LRC")
                        }
                        Text(
                            text = metaParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val preview = item.plainLyrics
                            .lineSequence()
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .take(2)
                            .joinToString(" / ")
                        if (preview.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = preview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricsViewerPane(
    state: SearchState,
    lines: List<String>,
    onCopyAll: () -> Unit,
    onCopySelected: () -> Unit,
    onDownloadLrc: () -> Unit,
    onToggleSelectionMode: () -> Unit,
    onToggleLine: (Int) -> Unit,
    onSelectAllLines: () -> Unit,
    onToggleHeader: () -> Unit,
    onToggleSynced: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = state.selectedResult
    if (result == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = AppIcons.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    modifier = Modifier.size(56.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Cari lagu atau tempel link Shazam / Genius",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Lirik bisa langsung disalin semua atau per baris.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    Column(modifier = modifier) {
        Text(
            text = result.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "${result.artist} • Sumber: ${result.source.displayName}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(onClick = onCopyAll) {
                Icon(AppIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Salin Semua")
            }

            OutlinedButton(onClick = onDownloadLrc) {
                Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Unduh .lrc")
            }

            OutlinedButton(onClick = onToggleSelectionMode) {
                Icon(
                    imageVector = if (state.selectionMode) AppIcons.CheckBox else AppIcons.CheckBoxOutlineBlank,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.selectionMode) "Selesai Pilih" else "Pilih Baris")
            }

            if (state.selectionMode) {
                OutlinedButton(onClick = onSelectAllLines) {
                    Icon(AppIcons.SelectAll, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pilih Semua")
                }
                if (state.selectedLines.isNotEmpty()) {
                    Button(onClick = onCopySelected) {
                        Text("Salin (${state.selectedLines.size} baris)")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.includeHeaderOnCopy,
                onClick = onToggleHeader,
                label = { Text("Sertakan Judul") },
            )
            if (!result.syncedLyrics.isNullOrBlank()) {
                FilterChip(
                    selected = state.showSyncedLyrics,
                    onClick = onToggleSynced,
                    label = { Text("Lirik LRC") },
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            itemsIndexed(lines) { index, line ->
                val isLineSelected = state.selectedLines.contains(index)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (isLineSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        )
                        .clickable(enabled = state.selectionMode) { onToggleLine(index) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    if (state.selectionMode) {
                        Icon(
                            imageVector = if (isLineSelected) AppIcons.CheckBox else AppIcons.CheckBoxOutlineBlank,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = line.ifBlank { " " },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
