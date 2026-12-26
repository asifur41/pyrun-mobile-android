package com.pyrun.mobile.editor

/**
 * The symbol buttons and the order they are shown in. With "smart order" on, the symbols used most come first.
 * Pure logic, no Android code.
 */
object SymbolOrder {
    /** Indent and unindent stay at the start of the two rows, whatever the counts say. */
    const val INDENT = "⇥"
    const val DEDENT = "⇤"

    val SYMBOLS = listOf(
        ":", "(", ")", "\"", "=", "[", "]", "'", ".", ",", "_", "{", "}", "#",
        "+", "-", "*", "/", "<", ">", "!", "%", "&", "|", "\\"
    )

    private const val LIMIT = 1_000_000

    /** Reads what [serialize] wrote. Anything unknown or damaged is ignored. */
    fun parse(stored: String): Map<String, Int> {
        val counts = HashMap<String, Int>()
        for (entry in stored.split(';')) {
            val code = entry.substringBefore('=').toIntOrNull() ?: continue
            val count = entry.substringAfter('=', "").toIntOrNull() ?: continue
            val symbol = SYMBOLS.firstOrNull { it[0].code == code } ?: continue
            if (count > 0) counts[symbol] = count.coerceAtMost(LIMIT)
        }
        return counts
    }

    /** Stored by character code, so that no symbol can clash with the separators. */
    fun serialize(counts: Map<String, Int>): String =
        SYMBOLS.filter { (counts[it] ?: 0) > 0 }.joinToString(";") { "${it[0].code}=${counts[it]}" }

    /** One more use of [symbol]. Text that is not on the bar is not counted. */
    fun bump(counts: Map<String, Int>, symbol: String): Map<String, Int> {
        if (symbol !in SYMBOLS) return counts
        val out = HashMap(counts)
        out[symbol] = (out[symbol] ?: 0) + 1
        // Halving keeps the numbers small and lets new habits overtake old ones.
        return if ((out[symbol] ?: 0) < LIMIT) out else out.mapValues { it.value / 2 }
    }

    /** Most used first; equal counts keep the normal order. */
    fun order(counts: Map<String, Int>, smart: Boolean): List<String> =
        if (!smart) SYMBOLS else SYMBOLS.sortedByDescending { counts[it] ?: 0 }

    /**
     * Splits [ordered] into the two rows. The first [visibleColumns] go across the top, the next ones across the
     * bottom, so everything most used is on screen without scrolling. The rest follows, a column at a time.
     */
    fun rows(ordered: List<String>, visibleColumns: Int): Pair<List<String>, List<String>> {
        val columns = visibleColumns.coerceIn(1, maxOf(1, (ordered.size + 1) / 2))
        val top = ordered.take(columns).toMutableList()
        val bottom = ordered.drop(columns).take(columns).toMutableList()
        ordered.drop(columns * 2).forEachIndexed { i, symbol -> (if (i % 2 == 0) top else bottom).add(symbol) }
        return top to bottom
    }
}
