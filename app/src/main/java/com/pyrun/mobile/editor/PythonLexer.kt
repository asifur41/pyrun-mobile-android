package com.pyrun.mobile.editor

enum class SpanKind { STRING, COMMENT }

/** A string or comment in the source. [closed] is false for a string that has no closing quote yet. */
data class TextSpan(val start: Int, val end: Int, val kind: SpanKind, val closed: Boolean = true)

/**
 * Finds strings and comments with a single forward scan.
 * A hand-written loop on purpose: a regex such as (?:\\.|[^"])* recurses once per character in java.util.regex
 * and overflows the stack on long string literals.
 */
object PythonLexer {

    fun scan(text: CharSequence): List<TextSpan> {
        val out = ArrayList<TextSpan>()
        val n = text.length
        var i = 0
        while (i < n) {
            val c = text[i]
            if (c == '#') {
                var j = i + 1
                while (j < n && text[j] != '\n') j++
                out += TextSpan(i, j, SpanKind.COMMENT)
                i = j
            } else if (c == '"' || c == '\'') {
                val start = prefixStart(text, i)
                val triple = i + 2 < n && text[i + 1] == c && text[i + 2] == c
                var j = i + if (triple) 3 else 1
                var closed = false
                while (j < n) {
                    val d = text[j]
                    if (d == '\\') { j += 2; continue }
                    if (triple) {
                        if (d == c && j + 2 < n && text[j + 1] == c && text[j + 2] == c) { j += 3; closed = true; break }
                    } else {
                        if (d == c) { j++; closed = true; break }
                        if (d == '\n') break
                    }
                    j++
                }
                j = minOf(j, n)
                out += TextSpan(start, j, SpanKind.STRING, closed)
                i = j
            } else {
                i++
            }
        }
        return out
    }

    /** Includes an r/b/f/u prefix of one or two letters, but only if it is not the tail of a longer name. */
    private fun prefixStart(text: CharSequence, quote: Int): Int {
        var s = quote
        while (s > 0 && quote - s < 2 && text[s - 1] in "rRbBfFuU") s--
        if (s > 0 && isWord(text[s - 1])) return quote
        return s
    }

    fun isWord(c: Char) = c.isLetterOrDigit() || c == '_'

    /** The span the cursor at [pos] is inside (typing there continues the string or comment), or null. */
    fun spanAt(spans: List<TextSpan>, pos: Int): TextSpan? {
        for (s in spans) {
            if (s.start >= pos) break
            if (pos < s.end) return s
            if (pos == s.end && (s.kind == SpanKind.COMMENT || !s.closed)) return s
        }
        return null
    }

    /** [text] with string contents and comments blanked, so brackets and colons can be counted safely. */
    fun codeOnly(text: CharSequence): String {
        val sb = StringBuilder(text)
        for (s in scan(text)) {
            for (i in s.start until s.end) {
                if (sb[i] == '\n') continue
                sb.setCharAt(i, if (s.kind == SpanKind.STRING) '_' else ' ')
            }
        }
        return sb.toString()
    }
}
