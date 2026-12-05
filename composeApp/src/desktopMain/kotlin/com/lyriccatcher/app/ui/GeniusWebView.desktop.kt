package com.lyriccatcher.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import com.lyriccatcher.app.data.LyricsCleaner
import java.awt.Desktop
import java.net.URI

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
    val clipboard = LocalClipboardManager.current

    Column(
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Text(
            text = "Mode Web Genius / Shazam (Desktop)",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Buka halaman Genius di browser, salin liriknya, lalu tempel ke LyricCatcher untuk memilih baris atau menyalin ulang.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = addressText,
            onValueChange = {
                addressText = it
                onUrlChange(it)
            },
            label = { Text("URL Genius / Lirik") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    runCatching {
                        val target = if (addressText.startsWith("http", ignoreCase = true)) {
                            addressText
                        } else {
                            "https://$addressText"
                        }
                        Desktop.getDesktop().browse(URI(target))
                    }
                },
            ) {
                Text("Buka di Browser")
            }

            OutlinedButton(
                onClick = {
                    val pasted = LyricsCleaner.clean(clipboard.getText()?.text?.trim().orEmpty())
                    if (pasted.isBlank()) {
                        onCopyLyricsDirectly("", "Clipboard kosong. Salin lirik dari browser terlebih dahulu.")
                    } else {
                        val src = if (addressText.contains("shazam.com", ignoreCase = true)) "Shazam" else "Genius"
                        onLyricsExtracted("Lirik dari Web", src, pasted, addressText)
                    }
                },
            ) {
                Text("Tempel Lirik dari Clipboard")
            }
        }
    }
}
