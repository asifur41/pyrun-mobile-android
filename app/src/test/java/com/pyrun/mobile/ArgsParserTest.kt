package com.pyrun.mobile

import com.pyrun.mobile.runtime.ArgsParser
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ArgsParserTest {
    private fun args(input: String) = (ArgsParser.parse(input) as ArgsParser.Result.Ok).args
    private fun fails(input: String) = assertTrue(ArgsParser.parse(input) is ArgsParser.Result.Error, input)

    @Test fun `spaces separate values`() {
        assertEquals(listOf("a", "b", "c"), args("  a \t b   c  "))
        assertTrue(args("").isEmpty())
        assertTrue(args("   ").isEmpty())
    }

    @Test fun `quotes keep spaces and join with what touches them`() {
        assertEquals(listOf("Jane Doe", "a b"), args("\"Jane Doe\" 'a b'"))
        assertEquals(listOf("ab cd"), args("a\"b c\"d"))
        assertEquals(listOf("", "x", ""), args("\"\" x ''"))
        assertEquals(listOf("don't"), args("\"don't\""))
    }

    @Test fun `backslash follows the shell rules`() {
        assertEquals(listOf("a b"), args("a\\ b"))
        assertEquals(listOf("say \"hi\""), args("\"say \\\"hi\\\"\""))
        assertEquals(listOf("C:\\new"), args("\"C:\\new\""))
        assertEquals(listOf("a\\n"), args("'a\\n'"))
        assertEquals(listOf("\""), args("\\\""))
    }

    @Test fun `nothing is expanded or treated as a command`() {
        assertEquals(listOf("\$HOME", "*.py", "a;rm", "|", "`x`"), args("\$HOME *.py a;rm | `x`"))
    }

    @Test fun `malformed quoting is reported`() {
        fails("\"abc")
        fails("'abc")
        fails("don't")
        fails("abc\\")
        fails("\"abc\\\"")
        val error = ArgsParser.parse("ab \"c") as ArgsParser.Result.Error
        assertTrue("position 4" in error.message)
    }

    @Test fun `size limits`() {
        fails("a ".repeat(ArgsParser.MAX_ARGS + 1))
        fails("a".repeat(ArgsParser.MAX_CHARS + 1))
        assertEquals(ArgsParser.MAX_ARGS, args("a ".repeat(ArgsParser.MAX_ARGS)).size)
    }
}
