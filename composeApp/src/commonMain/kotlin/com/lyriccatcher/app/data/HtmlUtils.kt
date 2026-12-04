package com.lyriccatcher.app.data

object HtmlUtils {
    private val brRegex = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val blockEndRegex = Regex("</(p|div|li|h[1-6])>", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("<[^>]+>")
    private val numericEntityRegex = Regex("&#(\\d+);")
    private val hexEntityRegex = Regex("&#x([0-9a-fA-F]+);")
    private val multiNewlineRegex = Regex("\\n{3,}")

    fun htmlToPlainText(html: String): String {
        val withNewlines = html
            .replace(brRegex, "\n")
            .replace(blockEndRegex, "\n")
        val stripped = withNewlines.replace(tagRegex, "")
        return decodeEntities(stripped)
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .replace(multiNewlineRegex, "\n\n")
            .trim()
    }

    fun decodeEntities(text: String): String {
        var result = text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#x27;", "'")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")

        result = numericEntityRegex.replace(result) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0x10FFFF) code.toChar().toString() else match.value
        }
        result = hexEntityRegex.replace(result) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0x10FFFF) code.toChar().toString() else match.value
        }
        return result
    }

    fun encodeUrlComponent(value: String): String {
        val bytes = value.encodeToByteArray()
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 'a'.code..'z'.code ||
                c in 'A'.code..'Z'.code ||
                c in '0'.code..'9'.code ||
                c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code
            ) {
                sb.append(c.toChar())
            } else if (c == ' '.code) {
                sb.append("%20")
            } else {
                sb.append('%')
                sb.append(c.toString(16).uppercase().padStart(2, '0'))
            }
        }
        return sb.toString()
    }
}
