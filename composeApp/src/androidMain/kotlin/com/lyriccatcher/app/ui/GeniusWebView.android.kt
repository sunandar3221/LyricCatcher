package com.lyriccatcher.app.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lyriccatcher.app.data.LyricsCleaner
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val EXTRACT_LYRICS_JS = """
(function() {
  try {
    var rawTitle = document.title || '';
    var isShazam = /shazam\.com/i.test(location.hostname);
    var cleanTitle = rawTitle
      .replace(/:\s*Song Lyrics.*$/i, '')
      .replace(/\s*\|\s*Shazam.*$/i, '')
      .replace(/\s*Lyrics\s*\|\s*Genius.*$/i, '')
      .replace(/\s*\|\s*Genius.*$/i, '')
      .trim();
    var parts = cleanTitle.split(/\s+[–-]\s+/);
    var artist = 'Genius';
    var title = cleanTitle || 'Lirik';
    if (parts.length >= 2) {
      if (isShazam) {
        title = parts[0].trim();
        artist = parts.slice(1).join(' - ').trim();
      } else {
        artist = parts[0].trim();
        title = parts.slice(1).join(' - ').trim();
      }
    } else if (isShazam) {
      artist = 'Shazam';
    }

    var selected = window.getSelection ? window.getSelection().toString().trim() : '';
    if (selected && selected.length >= 10) {
      return JSON.stringify({ title: title, artist: artist, lyrics: selected, url: location.href });
    }

    var blocks = [];
    var containers = document.querySelectorAll('[data-lyrics-container="true"]');
    for (var i = 0; i < containers.length; i++) {
      var clone = containers[i].cloneNode(true);
      var excludes = clone.querySelectorAll('[data-exclude-from-selection="true"]');
      for (var j = 0; j < excludes.length; j++) {
        excludes[j].remove();
      }
      var brs = clone.querySelectorAll('br');
      for (var k = 0; k < brs.length; k++) {
        brs[k].replaceWith('\n');
      }
      var txt = (clone.innerText || clone.textContent || '').trim();
      if (txt) blocks.push(txt);
    }

    if (blocks.length === 0) {
      var fallbacks = document.querySelectorAll(
        '[data-test-id="lyrics"], [class*="TrackPageLyrics"], [class*="Lyrics_"] p, section[class*="lyrics"] p, .mxm-lyrics__content'
      );
      for (var f = 0; f < fallbacks.length; f++) {
        var fTxt = (fallbacks[f].innerText || fallbacks[f].textContent || '').trim();
        if (fTxt) blocks.push(fTxt);
      }
    }

    return JSON.stringify({
      title: title,
      artist: artist,
      lyrics: blocks.join('\n\n').trim(),
      url: location.href
    });
  } catch (e) {
    return JSON.stringify({ title: '', artist: '', lyrics: '', url: location.href });
  }
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun GeniusWebView(
    url: String,
    onUrlChange: (String) -> Unit,
    onLyricsExtracted: (title: String, artist: String, lyrics: String, url: String) -> Unit,
    onCopyLyricsDirectly: (text: String, message: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    var addressText by remember(url) { mutableStateOf(url) }
    var isLoading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    PlatformBackHandler(enabled = true) {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    LaunchedEffect(url) {
        val wv = webViewRef
        if (wv != null && wv.url != url) {
            wv.loadUrl(url)
        }
    }

    fun runExtract(copyOnly: Boolean) {
        val wv = webViewRef ?: return
        wv.evaluateJavascript(EXTRACT_LYRICS_JS) { rawJson ->
            val unquoted = runCatching {
                Json.parseToJsonElement(rawJson).jsonPrimitive.content
            }.getOrNull() ?: return@evaluateJavascript

            val obj = runCatching {
                Json.parseToJsonElement(unquoted).jsonObject
            }.getOrNull() ?: return@evaluateJavascript

            val lyrics = LyricsCleaner.clean(
                obj["lyrics"]?.jsonPrimitive?.content?.trim().orEmpty(),
            )
            val title = obj["title"]?.jsonPrimitive?.content?.trim().orEmpty()
            val artist = obj["artist"]?.jsonPrimitive?.content?.trim().orEmpty()
            val pageUrl = obj["url"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { addressText }

            if (lyrics.isBlank()) {
                onCopyLyricsDirectly("", "Lirik belum ditemukan di halaman ini. Buka halaman lagu dulu.")
            } else if (copyOnly) {
                val formatted = if (title.isNotBlank()) "$title - $artist\n\n$lyrics" else lyrics
                onCopyLyricsDirectly(formatted, "Lirik berhasil disalin!")
            } else {
                onLyricsExtracted(title, artist, lyrics, pageUrl)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            OutlinedTextField(
                value = addressText,
                onValueChange = { addressText = it },
                singleLine = true,
                modifier = Modifier.weight(1f),
                placeholder = { Text("https://genius.com/...") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(
                    onGo = {
                        val target = if (addressText.startsWith("http", ignoreCase = true)) {
                            addressText
                        } else {
                            "https://$addressText"
                        }
                        onUrlChange(target)
                        webViewRef?.loadUrl(target)
                    },
                ),
            )
            IconButton(onClick = { webViewRef?.reload() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Muat ulang")
            }
            TextButton(
                onClick = {
                    val home = "https://genius.com"
                    addressText = home
                    onUrlChange(home)
                    webViewRef?.loadUrl(home)
                },
            ) {
                Text("Genius")
            }
            TextButton(
                onClick = {
                    val shazam = "https://www.shazam.com"
                    addressText = shazam
                    onUrlChange(shazam)
                    webViewRef?.loadUrl(shazam)
                },
            ) {
                Text("Shazam")
            }
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean = false

                            override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                                isLoading = true
                                if (!pageUrl.isNullOrBlank()) {
                                    addressText = pageUrl
                                    onUrlChange(pageUrl)
                                }
                            }

                            override fun onPageFinished(view: WebView?, pageUrl: String?) {
                                isLoading = false
                                if (!pageUrl.isNullOrBlank()) {
                                    addressText = pageUrl
                                    onUrlChange(pageUrl)
                                }
                            }
                        }
                        loadUrl(url)
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                OutlinedButton(
                    onClick = { runExtract(copyOnly = false) },
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    Text("Ambil Lirik")
                }
                Button(
                    onClick = { runExtract(copyOnly = true) },
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    Text("Salin Langsung")
                }
            }
        }
    }
}
