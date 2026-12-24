package com.pyrun.mobile.ui

import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.pyrun.mobile.R
import com.pyrun.mobile.files.DocRef
import com.pyrun.mobile.utils.themeColor

/** Tabs for open files. Hidden while only one file is open. */
class TabStrip(
    private val scroll: HorizontalScrollView,
    private val row: LinearLayout,
    private val onSelect: (DocRef) -> Unit,
    private val onClose: (DocRef) -> Unit
) {
    fun render(docs: List<DocRef>, current: DocRef) {
        row.removeAllViews()
        scroll.visibility = if (docs.size > 1) View.VISIBLE else View.GONE
        if (docs.size <= 1) return
        val context = row.context
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        fun label(value: String, description: String?, click: () -> Unit) = TextView(context).apply {
            text = value
            contentDescription = description
            gravity = Gravity.CENTER
            minHeight = dp(40)
            minWidth = dp(32)
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { click() }
        }
        for (doc in docs) {
            val active = doc == current
            val tab = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                if (active) setBackgroundColor(context.themeColor(R.attr.pyEditorBg))
            }
            val color = context.themeColor(if (active) R.attr.pyEditorFg else R.attr.pyGutterFg)
            val name = if (doc.project == current.project) doc.file else doc.toString()
            tab.addView(label(name, null) { onSelect(doc) }.apply {
                setTextColor(color)
                if (active) typeface = Typeface.DEFAULT_BOLD
            })
            tab.addView(label("✕", context.getString(R.string.close_tab)) { onClose(doc) }.apply { setTextColor(color) })
            row.addView(tab, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            if (active) scroll.post { scroll.smoothScrollTo(tab.left, 0) }
        }
    }
}
