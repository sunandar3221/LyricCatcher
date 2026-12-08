package com.lyriccatcher.app.ui

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File

@Composable
actual fun rememberLrcSaver(): (fileName: String, content: String) -> Result<String> {
    val context = LocalContext.current
    return remember(context) {
        { fileName, content ->
            runCatching {
                val safeName = if (fileName.endsWith(".lrc", ignoreCase = true)) {
                    fileName
                } else {
                    "$fileName.lrc"
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/LyricCatcher")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("Gagal membuat file di folder Downloads")
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    } ?: error("Gagal menulis file .lrc")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Downloads/LyricCatcher/$safeName"
                } else {
                    val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                        ?: context.filesDir
                    if (!dir.exists()) dir.mkdirs()
                    val outFile = File(dir, safeName)
                    outFile.writeText(content, Charsets.UTF_8)
                    outFile.absolutePath
                }
            }
        }
    }
}
