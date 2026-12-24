package com.pyrun.mobile.editor

/** Python-aware editing helpers. All pure functions of (text, selection). */
object EditOps {
    const val INDENT = "    "
    private val DEDENT_AFTER = Regex("^(return|pass|break|continue|raise)\\b.*")

    /** What pressing Enter inserts when the text before the cursor is [before] ("\n" plus indentation). */
    fun newlineIndent(before: CharSequence): String {
        val lineStart = before.lastIndexOf('\n') + 1
        val line = before.subSequence(lineStart, before.length).toString()
        val indent = line.takeWhile { it == ' ' || it == '\t' }
        val spans = PythonLexer.scan(before)
        // Inside a multi-line string just keep the indentation.
        val inside = PythonLexer.spanAt(spans, before.length)
        if (inside?.kind == SpanKind.STRING) return "\n$indent"
        val code = PythonLexer.codeOnly(before).substring(lineStart).trim()
        val last = code.lastOrNull()
        return when {
            last == ':' || last == '(' || last == '[' || last == '{' -> "\n$indent$INDENT"
            DEDENT_AFTER.matches(code) && balanced(code) -> "\n" + indent.dropLast(minOf(INDENT.length, indent.length))
            else -> "\n$indent"
        }
    }

    private fun balanced(code: String) =
        code.count { it in "([{" } == code.count { it in ")]}" }

    private const val OPENERS = "([{"
    private const val CLOSERS = ")]}"

    /**
     * Called after the user typed the single character [c], which now sits at [at] in [text].
     * @return a follow-up edit (add the closing character, or skip over an existing one), or null.
     */
    fun autoPair(text: String, at: Int, c: Char): TextEdit? {
        if (at !in text.indices || text[at] != c) return null
        val next = text.getOrNull(at + 1)
        val before = text.substring(0, at)
        val inside = PythonLexer.spanAt(PythonLexer.scan(before), before.length)
        val isQuote = c == '"' || c == '\''
        // Typing a closer that is already there just moves over it.
        if (next == c && (c in CLOSERS && inside == null || isQuote && inside?.kind == SpanKind.STRING)) {
            if (isQuote && before.endsWith("\\")) return null
            return TextEdit(at + 1, at + 2, "", at + 1)
        }
        if (inside != null) return null
        if (next != null && !next.isWhitespace() && next !in CLOSERS && next != ':' && next != ',') return null
        val closer = when {
            c in OPENERS -> CLOSERS[OPENERS.indexOf(c)]
            isQuote -> {
                val prev = before.lastOrNull()
                if (prev == c) return null // part of """ or ''
                val prefix = before.takeLastWhile { PythonLexer.isWord(it) }
                if (prefix.isNotEmpty() && prefix.lowercase() !in setOf("r", "b", "f", "u", "rb", "br", "rf", "fr")) return null
                c
            }
            else -> return null
        }
        return TextEdit(at + 1, at + 1, closer.toString(), at + 1)
    }

    private data class Block(val start: Int, val end: Int)

    /** Whole lines touched by the selection (end excludes the final newline). */
    private fun lineBlock(text: String, selStart: Int, selEnd: Int): Block {
        val a = minOf(selStart, selEnd).coerceIn(0, text.length)
        var b = maxOf(selStart, selEnd).coerceIn(0, text.length)
        if (b > a && text[b - 1] == '\n') b--
        val start = text.lastIndexOf('\n', a - 1).let { if (a == 0) 0 else it + 1 }
        val end = text.indexOf('\n', b).let { if (it < 0) text.length else it }
        return Block(start, end)
    }

    private fun rewriteLines(text: String, selStart: Int, selEnd: Int, change: (List<String>) -> List<String>): TextEdit {
        val block = lineBlock(text, selStart, selEnd)
        val old = text.substring(block.start, block.end)
        val lines = old.split('\n')
        val replaced = change(lines).joinToString("\n")
        return if (selStart == selEnd) {
            val caret = (selStart + (replaced.length - old.length)).coerceIn(block.start, block.start + replaced.length)
            TextEdit(block.start, block.end, replaced, caret)
        } else {
            TextEdit(block.start, block.end, replaced, block.start, block.start + replaced.length)
        }
    }

    fun indent(text: String, selStart: Int, selEnd: Int): TextEdit =
        rewriteLines(text, selStart, selEnd) { lines -> lines.map { if (it.isBlank() && lines.size > 1) it else INDENT + it } }

    fun dedent(text: String, selStart: Int, selEnd: Int): TextEdit =
        rewriteLines(text, selStart, selEnd) { lines ->
            lines.map { line ->
                if (line.startsWith("\t")) line.substring(1)
                else line.substring(minOf(INDENT.length, line.length - line.trimStart(' ').length))
            }
        }

    /** Comments the selected lines with "# ", or removes it if every non-blank line already has it. */
    fun toggleComment(text: String, selStart: Int, selEnd: Int): TextEdit =
        rewriteLines(text, selStart, selEnd) { lines ->
            val code = lines.filter { it.isNotBlank() }
            if (code.isEmpty()) return@rewriteLines lines
            if (code.all { it.trimStart().startsWith("#") }) {
                lines.map { line ->
                    val i = line.indexOf('#')
                    if (i < 0) line else line.removeRange(i, if (line.getOrNull(i + 1) == ' ') i + 2 else i + 1)
                }
            } else {
                val column = code.minOf { it.length - it.trimStart().length }
                lines.map { if (it.isBlank()) it else it.substring(0, column) + "# " + it.substring(column) }
            }
        }

    /** Offset of the first character of 1-based [line], clamped to the document. */
    fun lineStart(text: CharSequence, line: Int): Int {
        var current = 1
        var offset = 0
        var i = 0
        while (current < line && i < text.length) {
            if (text[i] == '\n') { current++; offset = i + 1 }
            i++
        }
        return offset
    }

    fun lineNumber(text: CharSequence, offset: Int): Int {
        var line = 1
        for (i in 0 until offset.coerceIn(0, text.length)) if (text[i] == '\n') line++
        return line
    }
}
