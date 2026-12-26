package com.pyrun.mobile.editor

import android.text.Editable
import android.text.Spannable
import android.text.style.ForegroundColorSpan

enum class TokenType { KEYWORD, BUILTIN, STRING, NUMBER, COMMENT, DECORATOR, SELF }

data class Token(val start: Int, val end: Int, val type: TokenType)

/** Pure tokenizer (JVM-testable). Strings and comments come from [PythonLexer]; the rest is matched between them. */
class SyntaxHighlighter {

    companion object {
        const val MAX_CHARS = 200_000

        private val CODE = Regex(
            listOf(
                """(?<![\w)\]}])(@[A-Za-z_][\w.]*)""",                                                                  // 1 decorator
                """(\b(?:0[xX][0-9a-fA-F_]+|0[bB][01_]+|0[oO][0-7_]+|\d[\d_]*(?:\.[\d_]*)?(?:[eE][+-]?\d+)?[jJ]?))""", // 2 number
                """([A-Za-z_]\w*)"""                                                                                     // 3 identifier
            ).joinToString("|")
        )
    }

    fun tokenize(text: CharSequence): List<Token> {
        if (text.length > MAX_CHARS) return emptyList()
        val out = ArrayList<Token>()
        var from = 0
        for (span in PythonLexer.scan(text)) {
            code(text, from, span.start, out)
            out += Token(span.start, span.end, if (span.kind == SpanKind.COMMENT) TokenType.COMMENT else TokenType.STRING)
            from = span.end
        }
        code(text, from, text.length, out)
        return out
    }

    private fun code(text: CharSequence, from: Int, to: Int, out: MutableList<Token>) {
        if (from >= to) return
        for (m in CODE.findAll(text.substring(from, to))) {
            val g = m.groups
            val type: TokenType = when {
                g[1] != null -> TokenType.DECORATOR
                g[2] != null -> TokenType.NUMBER
                else -> when {
                    m.value in PythonVocabulary.KEYWORDS -> TokenType.KEYWORD
                    m.value in PythonVocabulary.BUILTINS -> TokenType.BUILTIN
                    m.value == "self" || m.value == "cls" -> TokenType.SELF
                    else -> continue
                }
            }
            out += Token(from + m.range.first, from + m.range.last + 1, type)
        }
    }
}

class SyntaxPalette(val colors: Map<TokenType, Int>)

private class SyntaxSpan(color: Int) : ForegroundColorSpan(color)

object SyntaxSpans {
    fun clear(text: Editable) {
        for (s in text.getSpans(0, text.length, SyntaxSpan::class.java)) text.removeSpan(s)
    }

    fun apply(text: Editable, highlighter: SyntaxHighlighter, palette: SyntaxPalette) {
        clear(text)
        for (t in highlighter.tokenize(text)) {
            val color = palette.colors[t.type] ?: continue
            text.setSpan(SyntaxSpan(color), t.start, t.end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
