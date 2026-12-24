package com.pyrun.mobile

import com.pyrun.mobile.editor.EditOps
import com.pyrun.mobile.editor.PythonFormatter
import com.pyrun.mobile.editor.Snippets
import com.pyrun.mobile.editor.TextEdit
import com.pyrun.mobile.editor.TextSearch
import com.pyrun.mobile.editor.UndoRedo
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class AutoIndentTest {
    @Test fun `indent after a colon even with a trailing comment`() {
        assertEquals("\n    ", EditOps.newlineIndent("if x:"))
        assertEquals("\n        ", EditOps.newlineIndent("    for a in b:  # loop"))
    }
    @Test fun `a colon inside a string or comment does not indent`() {
        assertEquals("\n", EditOps.newlineIndent("x = 'a:'"))
        assertEquals("\n", EditOps.newlineIndent("x = 1  # note:"))
    }
    @Test fun `dedent after return and pass`() {
        assertEquals("\n", EditOps.newlineIndent("def f():\n    return 1"))
        assertEquals("\n    ", EditOps.newlineIndent("        pass"))
        // An unfinished return (open bracket) keeps the indentation.
        assertEquals("\n    ", EditOps.newlineIndent("    return max(a,"))
    }
    @Test fun `open bracket indents and multi-line strings keep their indentation`() {
        assertEquals("\n    ", EditOps.newlineIndent("items = ["))
        assertEquals("\n  ", EditOps.newlineIndent("s = \"\"\"\n  text:"))
    }
}

class AutoPairTest {
    private fun type(before: String, c: Char, after: String = ""): String {
        val text = before + c + after
        return EditOps.autoPair(text, before.length, c)?.applyTo(text) ?: text
    }
    @Test fun `closes brackets and quotes`() {
        assertEquals("print()", type("print", '('))
        assertEquals("x = \"\"", type("x = ", '"'))
        assertEquals("x = f''", type("x = f", '\''))
    }
    @Test fun `typing over an existing closer does not double it`() {
        assertEquals("f()", type("f(", ')', ")"))
        assertEquals("x = 'a'", type("x = 'a", '\'', "'"))
    }
    @Test fun `no pairing inside strings, comments, words or before text`() {
        assertEquals("'a(", type("'a", '('))
        assertEquals("# (", type("# ", '('))
        assertEquals("don'", type("don", '\''))
        assertEquals("(x", type("", '(', "x"))
    }
}

class LineEditTest {
    private fun run(source: String, a: Int, b: Int, op: (String, Int, Int) -> TextEdit) = op(source, a, b).applyTo(source)

    @Test fun `comment toggles on and off keeping indentation`() {
        val source = "if x:\n    a = 1\n\n    b = 2"
        val commented = run(source, 6, source.length, EditOps::toggleComment)
        assertEquals("if x:\n    # a = 1\n\n    # b = 2", commented)
        assertEquals(source, run(commented, 6, commented.length, EditOps::toggleComment))
    }
    @Test fun `indent and dedent whole lines`() {
        assertEquals("    a\n    b", run("a\nb", 0, 3, EditOps::indent))
        assertEquals("a\nb", run("    a\n  b", 0, 9, EditOps::dedent))
    }
    @Test fun `selection ending at a line start excludes that line`() {
        assertEquals("    a\nb", run("a\nb", 0, 2, EditOps::indent))
    }
    @Test fun `empty document is safe`() {
        assertEquals("    ", run("", 0, 0, EditOps::indent))
        assertEquals("", run("", 0, 0, EditOps::toggleComment))
    }
    @Test fun `line offsets`() {
        assertEquals(2, EditOps.lineStart("a\nb\nc", 2))
        assertEquals(4, EditOps.lineStart("a\nb\nc", 99))
        assertEquals(3, EditOps.lineNumber("a\nb\nc", 4))
    }
}

class PythonFormatterTest {
    @Test fun `tabs trailing spaces and blank lines`() {
        assertEquals("def f():\n    return 1\n\n\nf()\n",
            PythonFormatter.format("\n\ndef f():\t \n\treturn 1   \n\n\n\n\nf()\n\n\n"))
    }
    @Test fun `multi-line string contents are untouched`() {
        val source = "s = \"\"\"a  \n\tb\n\n\n\n\nc  \"\"\"\n"
        assertEquals(source, PythonFormatter.format(source))
    }
    @Test fun `mixed tabs and spaces keep Python's meaning`() {
        assertEquals("if a:\n    if b:\n        x()\n", PythonFormatter.format("if a:\n    if b:\n\tx()"))
    }
    @Test fun `formatting is stable`() {
        val once = PythonFormatter.format("x = 1   \n\n\n\ny = 2")
        assertEquals(once, PythonFormatter.format(once))
    }
}

class UndoRedoTest {
    private var now = 0L
    private val history = UndoRedo(clock = { now })
    private var text = ""

    private fun edit(start: Int, removed: Int, inserted: String, after: Long = 100) {
        now += after
        history.record(start, text.substring(start, start + removed), inserted)
        text = text.substring(0, start) + inserted + text.substring(start + removed)
    }
    private fun undo() { history.undo().forEach { text = it.applyTo(text) } }
    private fun redo() { history.redo().forEach { text = it.applyTo(text) } }

    @Test fun `continuous typing is one step and a pause starts another`() {
        edit(0, 0, "a"); edit(1, 0, "b"); edit(2, 0, "c", after = 2000)
        undo(); assertEquals("ab", text)
        undo(); assertEquals("", text)
        redo(); redo(); assertEquals("abc", text)
    }
    @Test fun `auto-closed bracket is undone with the typed one`() {
        edit(0, 0, "(", after = 5000); history.joinNext(); edit(1, 0, ")")
        undo(); assertEquals("", text)
        redo(); assertEquals("()", text)
    }
    @Test fun `new typing clears redo`() {
        edit(0, 0, "a"); undo(); edit(0, 0, "z")
        assertFalse(history.canRedo)
    }
    @Test fun `history is bounded`() {
        val small = UndoRedo(maxSteps = 3, clock = { now })
        repeat(10) { now += 5000; small.record(it, "", "x") }
        assertEquals(3, generateSequence { small.undo().takeIf { it.isNotEmpty() } }.count())
    }
    @Test fun `diff finds the smallest replacement`() {
        assertEquals(TextEdit(2, 2, "X", 3), TextEdit.diff("abcd", "abXcd"))
        assertNull(TextEdit.diff("same", "same"))
    }
}

class TextSearchTest {
    private fun query(p: String, regex: Boolean = false, case: Boolean = false) = TextSearch.Query(p, regex, case)
    private fun replaced(text: String, q: TextSearch.Query, with: String) =
        (TextSearch.replaceAll(text, q, with) as TextSearch.Replacement.Done).text

    @Test fun `plain search treats symbols literally and can match case`() {
        assertEquals(2, TextSearch.findAll("a.b A.B axb", query("a.b")).matches.size)
        assertEquals(1, TextSearch.findAll("a.b A.B axb", query("a.b", case = true)).matches.size)
    }
    @Test fun `regex groups and escapes`() {
        assertEquals("y=x", replaced("x=y", query("(\\w)=(\\w)", regex = true), "$2=$1"))
        assertEquals("a\nb", replaced("a;b", query(";", regex = true), "\\n"))
    }
    @Test fun `plain replacement is literal`() {
        assertEquals("$1\\n", replaced("x", query("x"), "$1\\n"))
    }
    @Test fun `bad patterns are reported, not thrown`() {
        assertNotNull(TextSearch.findAll("abc", query("(", regex = true)).error)
        assertTrue(TextSearch.replaceAll("abc", query("a", regex = true), "$5") is TextSearch.Replacement.Failed)
    }
    @Test fun `empty matches are ignored`() {
        assertTrue(TextSearch.findAll("abc", query("x*", regex = true)).matches.isEmpty())
    }
    @Test fun `next and previous wrap around`() {
        val m = TextSearch.findAll("aXaXa", query("x")).matches
        assertEquals(0, TextSearch.nextIndex(m, 4))
        assertEquals(1, TextSearch.previousIndex(m, 0))
    }
}

class SnippetTest {
    @Test fun `expansion is indented and places the cursor`() {
        val (body, cursor) = Snippets.matching("wh").single().expand("    ")
        assertEquals("while :\n        pass", body)
        assertEquals(6, cursor)
    }
}
