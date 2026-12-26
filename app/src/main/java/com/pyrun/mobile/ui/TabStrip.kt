package com.pyrun.mobile.ui

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.pyrun.mobile.R
import com.pyrun.mobile.files.DocRef
import com.pyrun.mobile.utils.themeColor

/** Browser-like tabs for open files, with "+" for a new one. Shown when "Open several files" is on. */
class TabStrip(
    private val scroll: HorizontalScrollView,
    private val row: LinearLayout,
    private val onSelect: (DocRef) -> Unit,
    private val onClose: (DocRef) -> Unit,
    private val onNew: () -> Unit
) {
    fun render(docs: List<DocRef>, current: DocRef, enabled: Boolean) {
        row.removeAllViews()
        scroll.visibility = if (enabled) View.VISIBLE else View.GONE
        if (!enabled) return
        val context = row.context
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        fun label(value: String, description: String?, click: () -> Unit) = TextView(context).apply {
            text = value
            contentDescription = description
            gravity = Gravity.CENTER
            isFocusable = true
            minWidth = dp(32)
            setPadding(dp(10), 0, dp(6), 0)
            setOnClickListener { click() }
        }
        for (doc in docs) {
            val active = doc == current
            val tab = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(context.themeColor(if (active) R.attr.pyCard else R.attr.pyEditorBg))
                }
            }
            val color = context.themeColor(if (active) R.attr.pyEditorFg else R.attr.pyHint)
            val name = if (doc.project == current.project) doc.file else doc.toString()
            tab.addView(label(name, null) { onSelect(doc) }.apply {
                setTextColor(color)
                if (active) typeface = Typeface.DEFAULT_BOLD
            }, LinearLayout.LayoutParams(WRAP, dp(34)))
            // The last tab cannot be closed: there is always a file in the editor.
            if (docs.size > 1) {
                val close = label("✕", "${context.getString(R.string.close_tab)} $name") { onClose(doc) }
                close.setTextColor(color)
                tab.addView(close, LinearLayout.LayoutParams(WRAP, dp(34)))
            } else {
                tab.setPadding(0, 0, dp(6), 0)
            }
            val params = LinearLayout.LayoutParams(WRAP, dp(34))
            params.setMargins(dp(3), dp(3), dp(3), dp(3))
            row.addView(tab, params)
            if (active) scroll.post { scroll.smoothScrollTo((tab.left - dp(32)).coerceAtLeast(0), 0) }
        }
        val plus = ImageView(context).apply {
            setImageResource(R.drawable.ic_add)
            setColorFilter(context.themeColor(R.attr.pyEditorFg))
            contentDescription = context.getString(R.string.new_tab)
            isFocusable = true
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener { onNew() }
        }
        row.addView(plus, LinearLayout.LayoutParams(dp(44), dp(40)))
    }

    private companion object {
        const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    }
}
