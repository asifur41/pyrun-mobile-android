package com.pyrun.mobile.ui

import android.graphics.Typeface
import android.view.Gravity
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.pyrun.mobile.R
import com.pyrun.mobile.editor.SymbolOrder
import com.pyrun.mobile.utils.themeColor

/**
 * The two rows of symbol buttons above the keyboard. The order only changes in [render], never while the user is
 * tapping, so a key does not move from under the finger.
 */
class SymbolBar(
    private val scroll: HorizontalScrollView,
    private val top: LinearLayout,
    private val bottom: LinearLayout,
    private val onTap: (String) -> Unit
) {
    private var shown: List<List<String>> = emptyList()
    private var shownFace: Typeface? = null

    /** @param oneRow for very low screens (landscape with the keyboard up), where two rows do not fit. */
    fun render(counts: Map<String, Int>, smart: Boolean, face: Typeface, oneRow: Boolean) {
        val context = scroll.context
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val ordered = SymbolOrder.order(counts, smart)
        val rows = if (oneRow) {
            listOf(listOf(SymbolOrder.INDENT, SymbolOrder.DEDENT) + ordered, emptyList())
        } else {
            // One column is taken by the indent keys.
            val columns = context.resources.displayMetrics.widthPixels / dp(KEY_DP + 2 * GAP_DP) - 1
            val (first, second) = SymbolOrder.rows(ordered, columns)
            listOf(listOf(SymbolOrder.INDENT) + first, listOf(SymbolOrder.DEDENT) + second)
        }
        if (rows == shown && face == shownFace) return
        shown = rows
        shownFace = face

        listOf(top, bottom).forEachIndexed { index, row ->
            row.removeAllViews()
            for (symbol in rows[index]) {
                val key = TextView(context).apply {
                    text = symbol
                    typeface = face
                    textSize = 16f
                    gravity = Gravity.CENTER
                    isFocusable = true
                    setTextColor(context.themeColor(R.attr.pyEditorFg))
                    setBackgroundResource(R.drawable.bg_chip)
                    when (symbol) {
                        SymbolOrder.INDENT -> contentDescription = context.getString(R.string.indent)
                        SymbolOrder.DEDENT -> contentDescription = context.getString(R.string.dedent)
                    }
                    setOnClickListener { onTap(symbol) }
                }
                val params = LinearLayout.LayoutParams(dp(KEY_DP), dp(KEY_HEIGHT_DP))
                params.setMargins(dp(GAP_DP), dp(GAP_DP), dp(GAP_DP), dp(GAP_DP))
                row.addView(key, params)
            }
        }
        scroll.scrollTo(0, 0)
    }

    private companion object {
        const val KEY_DP = 42
        const val KEY_HEIGHT_DP = 38
        const val GAP_DP = 2
    }
}
