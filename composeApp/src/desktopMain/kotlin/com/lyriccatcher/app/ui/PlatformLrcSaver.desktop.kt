package com.lyriccatcher.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

@Composable
actual fun rememberLrcSaver(): (fileName: String, content: String) -> Result<String> {
    return remember {
        { fileName, content ->
            runCatching {
                val dialog = FileDialog(null as Frame?, "Simpan Lirik (.lrc)", FileDialog.SAVE)
                val downloadsDir = File(System.getProperty("user.home"), "Downloads")
                if (downloadsDir.exists()) {
                    dialog.directory = downloadsDir.absolutePath
                }
                dialog.file = if (fileName.endsWith(".lrc", ignoreCase = true)) {
                    fileName
                } else {
                    "$fileName.lrc"
                }
                dialog.isVisible = true

                val selectedFile = dialog.file
                val selectedDir = dialog.directory
                if (selectedFile.isNullOrBlank() || selectedDir.isNullOrBlank()) {
                    ""
                } else {
                    val finalName = if (selectedFile.endsWith(".lrc", ignoreCase = true)) {
                        selectedFile
                    } else {
                        "$selectedFile.lrc"
                    }
                    val target = File(selectedDir, finalName)
                    target.writeText(content, Charsets.UTF_8)
                    target.absolutePath
                }
            }
        }
    }
}
