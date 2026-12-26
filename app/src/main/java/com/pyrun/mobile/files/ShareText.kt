package com.pyrun.mobile.files

/** Prepares source and output for sharing. */
object ShareText {
    private const val OUTPUT_HEADER = "===== Output ====="

    /** The plain-text form: file name, source, then the output in its own clearly marked part. */
    fun compose(fileName: String, source: String, output: String?): String = buildString {
        append("===== ").append(fileName).append(" =====\n")
        append(source)
        if (source.isNotEmpty() && !source.endsWith("\n")) append('\n')
        if (!output.isNullOrBlank()) {
            append('\n').append(OUTPUT_HEADER).append('\n')
            append(output.trim('\n')).append('\n')
        }
    }

    /**
     * Tracebacks and printed paths can name the app's private folders. Project files become "project/file.py"
     * and any other private folder becomes "<app>".
     */
    fun scrubPaths(text: String, packageName: String): String {
        val profile = "user(?:_de)?/\\d+"
        // /data/data/…, /data/user/0/…, or /mnt/expand/<volume>/user/0/… for an app moved to adopted storage.
        val root = "(?:/data/(?:data|$profile)|/mnt/expand/[^/\\s\"']+/$profile)/" + Regex.escape(packageName)
        return text
            .replace(Regex("$root/files/projects/"), "")
            .replace(Regex("$root(?![\\w.])"), "<app>")
    }

    data class Clip(val text: String, val omittedLines: Int)

    /**
     * At most [maxLines] lines and [maxChars] characters of [text], from the start, or from the end if
     * [keepEnd] (the latest output matters most).
     */
    fun clip(text: String, maxLines: Int, maxChars: Int, keepEnd: Boolean = false): Clip {
        var from = 0
        var to = text.length
        if (keepEnd) {
            from = maxOf(0, to - maxChars)
            var seen = 0
            var i = to - 2 // a final newline does not start a new line
            while (i >= from) {
                if (text[i] == '\n' && ++seen == maxLines) { from = i + 1; break }
                i--
            }
        } else {
            to = minOf(to, maxChars)
            var seen = 0
            var i = 0
            while (i < to) {
                if (text[i] == '\n' && ++seen == maxLines) { to = i + 1; break }
                i++
            }
        }
        val dropped = if (keepEnd) text.substring(0, from) else text.substring(to)
        var omitted = dropped.count { it == '\n' }
        // A part line that was cut off counts too.
        if (dropped.isNotEmpty() && !dropped.endsWith("\n")) omitted++
        return Clip(text.substring(from, to), omitted)
    }
}
