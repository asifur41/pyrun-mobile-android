package com.pyrun.mobile

import com.pyrun.mobile.editor.SymbolOrder
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SymbolOrderTest {
    private fun used(vararg symbols: String) =
        symbols.fold(emptyMap<String, Int>()) { counts, symbol -> SymbolOrder.bump(counts, symbol) }

    @Test fun `the most used symbols come first and ties keep the normal order`() {
        val ordered = SymbolOrder.order(used("#", "=", "#", "#", "=", "+"), smart = true)
        assertEquals(listOf("#", "=", "+", ":", "("), ordered.take(5))
        assertEquals(SymbolOrder.SYMBOLS.size, ordered.distinct().size)
    }

    @Test fun `with smart order off the normal order is shown`() {
        assertEquals(SymbolOrder.SYMBOLS, SymbolOrder.order(used("#", "#"), smart = false))
    }

    @Test fun `counts survive being stored, separators included`() {
        val counts = used("=", "=", ":", "\\", "|", "\"")
        assertEquals(counts, SymbolOrder.parse(SymbolOrder.serialize(counts)))
    }

    @Test fun `damaged stored counts are ignored`() {
        assertTrue(SymbolOrder.parse("").isEmpty())
        assertTrue(SymbolOrder.parse(";;=;x=1;35;35=x;35=-2;9999=4").isEmpty())
        assertEquals(mapOf("#" to 3), SymbolOrder.parse("junk;35=3"))
    }

    @Test fun `ordinary typing is not counted`() {
        val counts = used("=")
        assertSame(counts, SymbolOrder.bump(counts, "a"))
        assertSame(counts, SymbolOrder.bump(counts, " "))
        assertSame(counts, SymbolOrder.bump(counts, SymbolOrder.INDENT))
    }

    @Test fun `huge counts are halved, keeping their order`() {
        val next = SymbolOrder.bump(mapOf("=" to 999_999, "#" to 10), "=")
        assertEquals(500_000, next.getValue("="))
        assertEquals(5, next.getValue("#"))
    }

    @Test fun `the two rows start with the most used and lose nothing`() {
        val ordered = SymbolOrder.SYMBOLS
        val (top, bottom) = SymbolOrder.rows(ordered, visibleColumns = 7)
        assertEquals(ordered.take(7), top.take(7))
        assertEquals(ordered.drop(7).take(7), bottom.take(7))
        assertEquals(ordered.sorted(), (top + bottom).sorted())
        assertTrue(top.size - bottom.size in 0..1)
    }

    @Test fun `unusual screen widths still give two usable rows`() {
        for (columns in listOf(-1, 0, 1, 13, 500)) {
            val (top, bottom) = SymbolOrder.rows(SymbolOrder.SYMBOLS, columns)
            assertEquals(SymbolOrder.SYMBOLS.size, top.size + bottom.size, "columns $columns")
            assertTrue(bottom.isNotEmpty(), "columns $columns")
        }
    }
}
