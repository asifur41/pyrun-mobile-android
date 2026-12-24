package com.pyrun.mobile.ui

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import com.pyrun.mobile.R
import com.pyrun.mobile.databinding.FindBarBinding
import com.pyrun.mobile.editor.CodeEditorView
import com.pyrun.mobile.editor.TextEdit
import com.pyrun.mobile.editor.TextSearch
import com.pyrun.mobile.utils.themeColor

/** The find / replace panel under the editor. */
class FindBar(
    private val b: FindBarBinding,
    private val editor: CodeEditorView,
    private val onVisibilityChanged: (Boolean) -> Unit
) {
    val isShown: Boolean get() = b.root.visibility == View.VISIBLE

    init {
        b.findNext.setOnClickListener { step(forward = true) }
        b.findPrevious.setOnClickListener { step(forward = false) }
        b.findClose.setOnClickListener { hide() }
        b.replaceOne.setOnClickListener { replaceOne() }
        b.replaceAll.setOnClickListener { replaceAll() }
        b.findCase.setOnCheckedChangeListener { _, _ -> searchFromCursor() }
        b.findRegex.setOnCheckedChangeListener { _, _ -> searchFromCursor() }
        b.findText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = searchFromCursor()
        })
        b.findText.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) { step(forward = true); true } else false
        }
    }

    fun show() {
        val selected = editor.text?.substring(
            minOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0),
            maxOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0)
        ).orEmpty()
        b.root.visibility = View.VISIBLE
        onVisibilityChanged(true)
        if (selected.isNotEmpty() && '\n' !in selected) b.findText.setText(selected)
        b.findText.requestFocus()
        b.findText.selectAll()
    }

    fun hide() {
        if (!isShown) return
        b.root.visibility = View.GONE
        editor.clearMarks()
        editor.requestFocus()
        onVisibilityChanged(false)
    }

    private fun query() =
        TextSearch.Query(b.findText.text.toString(), b.findRegex.isChecked, b.findCase.isChecked)

    private fun matches(): List<IntRange>? {
        val result = TextSearch.findAll(editor.text.toString(), query())
        result.error?.let { b.findStatus.text = it; editor.clearMarks(); return null }
        if (result.matches.isEmpty()) {
            b.findStatus.text = if (query().pattern.isEmpty()) "" else "No match"
            editor.clearMarks()
            return null
        }
        return result.matches
    }

    private fun searchFromCursor() {
        if (!isShown) return
        val found = matches() ?: return
        select(found, TextSearch.nextIndex(found, editor.selectionStart))
    }

    private fun step(forward: Boolean) {
        val found = matches() ?: return
        val index = if (forward) TextSearch.nextIndex(found, editor.selectionEnd)
        else TextSearch.previousIndex(found, editor.selectionStart)
        select(found, index)
    }

    private fun select(found: List<IntRange>, index: Int) {
        val range = found[index]
        editor.setSelection(range.first, range.last + 1)
        editor.markRange(range.first, range.last + 1, editor.context.themeColor(R.attr.pyMatchMark))
        editor.bringPointIntoView(range.first)
        val more = if (found.size >= TextSearch.MAX_MATCHES) "+" else ""
        b.findStatus.text = "${index + 1} of ${found.size}$more"
    }

    private fun replaceOne() {
        val start = editor.selectionStart
        val match = TextSearch.replacementAt(editor.text.toString(), query(), b.replaceText.text.toString(), start)
        if (match != null && match.first.last + 1 == editor.selectionEnd) {
            val (range, replacement) = match
            editor.apply(TextEdit(range.first, range.last + 1, replacement, range.first + replacement.length))
        }
        step(forward = true)
    }

    private fun replaceAll() {
        when (val r = TextSearch.replaceAll(editor.text.toString(), query(), b.replaceText.text.toString())) {
            is TextSearch.Replacement.Failed -> b.findStatus.text = r.message
            is TextSearch.Replacement.Done -> {
                editor.replaceDocument(r.text)
                b.findStatus.text = if (r.count == 0) "No match" else "Replaced ${r.count}"
            }
        }
    }
}
