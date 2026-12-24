package com.pyrun.mobile.editor

/** Ready-made Python templates. "|" in [body] marks where the cursor goes. */
data class Snippet(val trigger: String, val title: String, private val body: String) {
    /** @return the text to insert at a line indented by [indent], and the cursor offset inside it. */
    fun expand(indent: String): Pair<String, Int> {
        val indented = body.replace("\n", "\n$indent")
        val cursor = indented.indexOf('|')
        return if (cursor < 0) indented to indented.length else indented.removeRange(cursor, cursor + 1) to cursor
    }
}

object Snippets {
    val ALL = listOf(
        Snippet("def", "Function", "def |():\n    pass"),
        Snippet("class", "Class", "class |:\n    def __init__(self):\n        pass"),
        Snippet("if", "if / else", "if |:\n    pass\nelse:\n    pass"),
        Snippet("for", "for loop", "for i in range(|):\n    pass"),
        Snippet("while", "while loop", "while |:\n    pass"),
        Snippet("try", "try / except", "try:\n    |pass\nexcept Exception as e:\n    print(e)"),
        Snippet("with", "Open a file", "with open(\"|\", encoding=\"utf-8\") as f:\n    text = f.read()"),
        Snippet("main", "Main guard", "def main():\n    |pass\n\n\nif __name__ == \"__main__\":\n    main()"),
        Snippet("input", "Read a number", "n = int(input(\"|Number: \"))"),
        Snippet("comp", "List comprehension", "[x for x in |]")
    )

    /** Snippets to offer while the user is typing [prefix] (two letters or more). */
    fun matching(prefix: String): List<Snippet> =
        if (prefix.length < 2) emptyList() else ALL.filter { it.trigger.startsWith(prefix) }
}
