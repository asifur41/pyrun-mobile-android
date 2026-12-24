package com.pyrun.mobile.runtime

/** Reads Python error output: where it happened, and a plain-English hint. */
object Tracebacks {
    private val FRAME = Regex("""File "([^"]+)", line (\d+)""")

    data class Location(val file: String, val line: Int)

    /**
     * The deepest traceback frame that is in the user's project. The script being run appears as a bare file name;
     * imported project files appear with their full path. Library frames are ignored.
     */
    fun locate(stderr: String, project: String, files: Collection<String>): Location? =
        FRAME.findAll(stderr).mapNotNull { m ->
            val path = m.groupValues[1]
            val name = path.substringAfterLast('/')
            val ours = name in files && (path == name || path.endsWith("/$project/$name"))
            val line = m.groupValues[2].toIntOrNull()
            if (ours && line != null) Location(name, line) else null
        }.lastOrNull()

    private val HINTS = mapOf(
        "SyntaxError" to "Check the marked line, and the line above it, for a missing bracket, quote or colon.",
        "IndentationError" to "Lines in the same block must start with the same number of spaces. Format can help with tabs.",
        "TabError" to "This file mixes tabs and spaces. Use Format to turn the tabs into spaces.",
        "NameError" to "A name is used before it is defined. Check the spelling and capital letters.",
        "TypeError" to "A value has the wrong type. input() always returns text; use int() or float() for numbers.",
        "ValueError" to "A function got a value it cannot use, for example int() on text that is not a number.",
        "IndexError" to "The index is past the end. A list of 3 items has indexes 0, 1 and 2.",
        "KeyError" to "That key is not in the dictionary. Try .get() or check with \"in\".",
        "AttributeError" to "That object has no such attribute or method. Check the spelling.",
        "ZeroDivisionError" to "Something was divided by zero.",
        "ModuleNotFoundError" to "Only Python's standard library and the files in this project can be imported.",
        "FileNotFoundError" to "The file is not in this project's folder.",
        "EOFError" to "input() was called but the input had already ended.",
        "RecursionError" to "A function keeps calling itself. Check that it has a stopping condition."
    )

    /** A hint for the last error line in [stderr], or null. */
    fun hint(stderr: String): String? {
        for (line in stderr.trimEnd().lineSequence().toList().asReversed()) {
            val type = line.substringBefore(':')
            HINTS[type]?.let { return it }
        }
        return null
    }
}
