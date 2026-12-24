package com.pyrun.mobile.editor

/** Find and replace over plain text. No Android types, so it is unit-tested on the JVM. */
object TextSearch {
    const val MAX_MATCHES = 10_000

    data class Query(val pattern: String, val isRegex: Boolean = false, val matchCase: Boolean = false)

    /** @property error non-null if the query cannot be used (bad regex, too complex). */
    data class Result(val matches: List<IntRange>, val error: String? = null)

    private fun compile(q: Query): Regex {
        val options = mutableSetOf(RegexOption.MULTILINE)
        if (!q.matchCase) options += RegexOption.IGNORE_CASE
        return Regex(if (q.isRegex) q.pattern else Regex.escape(q.pattern), options)
    }

    private fun <T> guard(onError: (String) -> T, block: () -> T): T = try {
        block()
    } catch (e: StackOverflowError) {
        onError("Pattern is too complex for this text")
    } catch (e: IndexOutOfBoundsException) {
        onError("The replacement refers to a group that does not exist")
    } catch (e: IllegalArgumentException) { // includes PatternSyntaxException
        onError("Invalid regular expression or replacement")
    }

    /** Ranges are start..end-inclusive. Empty matches (from patterns like ^ or x*) are skipped. */
    fun findAll(text: String, q: Query): Result {
        if (q.pattern.isEmpty()) return Result(emptyList())
        return guard({ Result(emptyList(), it) }) {
            Result(compile(q).findAll(text).map { it.range }.filter { !it.isEmpty() }.take(MAX_MATCHES).toList())
        }
    }

    /** Index of the first match starting at or after [from], wrapping to 0; -1 if there are none. */
    fun nextIndex(matches: List<IntRange>, from: Int): Int =
        if (matches.isEmpty()) -1 else matches.indexOfFirst { it.first >= from }.let { if (it < 0) 0 else it }

    /** Index of the last match starting before [from], wrapping to the end; -1 if there are none. */
    fun previousIndex(matches: List<IntRange>, from: Int): Int =
        if (matches.isEmpty()) -1 else matches.indexOfLast { it.first < from }.let { if (it < 0) matches.lastIndex else it }

    sealed class Replacement {
        data class Done(val text: String, val count: Int) : Replacement()
        data class Failed(val message: String) : Replacement()
    }

    /** In regex mode the replacement may use $1, $2 …; in plain mode it is inserted literally. */
    fun replaceAll(text: String, q: Query, replacement: String): Replacement {
        if (q.pattern.isEmpty()) return Replacement.Done(text, 0)
        return guard<Replacement>({ Replacement.Failed(it) }) {
            var count = 0
            val regex = compile(q)
            val out = regex.replace(text) { m ->
                if (m.value.isEmpty()) return@replace ""
                count++
                if (q.isRegex) expand(m, replacement) else replacement
            }
            Replacement.Done(out, count)
        }
    }

    /** Replacement text for the match that starts exactly at [start], or null if there is none. */
    fun replacementAt(text: String, q: Query, replacement: String, start: Int): Pair<IntRange, String>? =
        guard<Pair<IntRange, String>?>({ null }) {
            val m = compile(q).find(text, start)
            if (m == null || m.range.first != start || m.value.isEmpty()) null
            else m.range to (if (q.isRegex) expand(m, replacement) else replacement)
        }

    private fun expand(m: MatchResult, template: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < template.length) {
            val c = template[i]
            if (c == '\\' && i + 1 < template.length) {
                out.append(when (template[i + 1]) { 'n' -> '\n'; 't' -> '\t'; else -> template[i + 1] })
                i += 2
            } else if (c == '$' && i + 1 < template.length && template[i + 1].isDigit()) {
                out.append(m.groups[template[i + 1] - '0']?.value.orEmpty())
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }
}
