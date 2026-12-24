package com.pyrun.mobile.editor

/**
 * A deliberately conservative formatter. It only makes changes that cannot alter what the program does:
 * indentation tabs become spaces, trailing whitespace is removed, long runs of blank lines are shortened
 * and the file ends with one newline. Anything inside a multi-line string is left exactly as it was.
 */
object PythonFormatter {
    private const val MAX_BLANK = 2

    fun format(source: String): String {
        if (source.isBlank()) return source
        val src = source.replace("\r\n", "\n")
        val strings = PythonLexer.scan(src).filter { it.kind == SpanKind.STRING }
        fun inString(offset: Int) = strings.any { offset > it.start && offset < it.end }

        val lines = src.split('\n')
        val starts = IntArray(lines.size)
        for (i in 1 until lines.size) starts[i] = starts[i - 1] + lines[i - 1].length + 1

        // Python measures a tab as "to the next multiple of 8". A file that uses only tabs can safely use 4 per tab;
        // a file that mixes tabs and spaces must keep Python's own measure or its block structure would change.
        var tabs = false
        var spaces = false
        for ((i, line) in lines.withIndex()) {
            if (inString(starts[i]) || line.isBlank()) continue
            val indent = line.takeWhile { it == ' ' || it == '\t' }
            if ('\t' in indent) tabs = true
            if (' ' in indent) spaces = true
        }
        val tabStop = if (tabs && spaces) 8 else 4

        val out = ArrayList<String>(lines.size)
        var blank = 0
        for ((i, line) in lines.withIndex()) {
            val startsInString = inString(starts[i])
            val endsInString = inString(starts[i] + line.length)
            var result = line
            if (!startsInString) {
                val indent = line.takeWhile { it == ' ' || it == '\t' }
                if ('\t' in indent) {
                    var column = 0
                    for (c in indent) column = if (c == '\t') (column / tabStop + 1) * tabStop else column + 1
                    result = " ".repeat(column) + line.substring(indent.length)
                }
            }
            if (!endsInString) result = result.trimEnd(' ', '\t')
            if (!startsInString && result.isEmpty()) {
                blank++
                if (blank > MAX_BLANK || out.isEmpty()) continue
            } else {
                blank = 0
            }
            out += result
        }
        while (out.isNotEmpty() && out.last().isEmpty()) out.removeAt(out.lastIndex)
        return out.joinToString("\n") + "\n"
    }
}
