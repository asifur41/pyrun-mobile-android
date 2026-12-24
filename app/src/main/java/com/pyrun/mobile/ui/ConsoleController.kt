package com.pyrun.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.text.Editable
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import com.pyrun.mobile.R
import com.pyrun.mobile.databinding.ActivityCodeEditorBinding
import com.pyrun.mobile.runtime.OutputCapture
import com.pyrun.mobile.runtime.PythonEngine
import com.pyrun.mobile.settings.EditorSettings
import com.pyrun.mobile.utils.themeColor

/** The output panel: text, copy/share/clear, drag to resize, error shortcut and the input() row. */
class ConsoleController(
    private val b: ActivityCodeEditorBinding,
    private val settings: EditorSettings,
    /** Delivers a typed line (null = end of input). Returns false if the script is not waiting. */
    private val sendInput: (String?) -> Boolean,
    private val onLayoutChanged: () -> Unit
) {
    private val context: Context = b.root.context
    private val capture = OutputCapture(
        context.themeColor(R.attr.pyEditorFg),
        context.themeColor(R.attr.pyError),
        context.themeColor(R.attr.pySystem)
    )
    private val echoColor = context.themeColor(R.attr.pyAccent)
    private val text: Editable get() = b.consoleText.text as Editable

    val isShown: Boolean get() = b.consolePanel.visibility == View.VISIBLE
    /** True from the first input() of a run until the run ends. */
    val isTakingInput: Boolean get() = b.inputRow.visibility == View.VISIBLE

    init {
        b.consoleText.setText("", TextView.BufferType.EDITABLE)
        b.consoleClear.setOnClickListener { clear() }
        b.consoleClose.setOnClickListener { show(false) }
        b.consoleCopy.setOnClickListener { copy() }
        b.consoleShare.setOnClickListener { share() }
        b.inputSend.setOnClickListener { submit() }
        b.inputEof.setOnClickListener { endOfInput() }
        b.inputText.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEND || action == EditorInfo.IME_NULL) { submit(); true } else false
        }
        b.consoleHeader.setOnTouchListener { header, event -> drag(header, event) }
        applyShare(settings.consolePercent)
    }

    fun show(visible: Boolean) {
        b.consolePanel.visibility = if (visible) View.VISIBLE else View.GONE
        onLayoutChanged()
    }

    fun clear() {
        text.clear()
        hideErrorJump()
    }

    fun output(stream: PythonEngine.Stream, chunk: String) {
        capture.append(text, stream, chunk)
        scrollToEnd()
    }

    fun system(message: String) {
        capture.appendSystem(text, message)
        scrollToEnd()
    }

    fun showErrorJump(label: String, onClick: () -> Unit) {
        b.errorJump.text = label
        b.errorJump.setOnClickListener { onClick() }
        b.errorJump.visibility = View.VISIBLE
    }

    fun hideErrorJump() { b.errorJump.visibility = View.GONE }

    fun requestInput() {
        if (!isShown) b.consolePanel.visibility = View.VISIBLE
        b.inputRow.visibility = View.VISIBLE
        setSendEnabled(true)
        applyShare(maxOf(settings.consolePercent, INPUT_PERCENT))
        onLayoutChanged()
        b.inputText.requestFocus()
        keyboard().showSoftInput(b.inputText, InputMethodManager.SHOW_IMPLICIT)
        scrollToEnd()
    }

    fun endInput() {
        if (!isTakingInput) return
        // Close the keyboard so that keys meant for the script are not typed into the code.
        if (b.inputText.hasFocus()) {
            keyboard().hideSoftInputFromWindow(b.inputText.windowToken, 0)
            b.inputText.clearFocus()
        }
        b.inputText.setText("")
        b.inputRow.visibility = View.GONE
        applyShare(settings.consolePercent)
        onLayoutChanged()
    }

    private fun submit() {
        val line = b.inputText.text.toString()
        if (!sendInput(line)) return
        capture.appendInput(text, line + "\n", echoColor)
        b.inputText.setText("")
        setSendEnabled(false)
        scrollToEnd()
    }

    private fun endOfInput() {
        if (!sendInput(null)) return
        system("[end of input]\n")
        setSendEnabled(false)
    }

    private fun setSendEnabled(enabled: Boolean) {
        for (v in listOf(b.inputSend, b.inputEof)) {
            v.isEnabled = enabled
            v.alpha = if (enabled) 1f else 0.4f
        }
    }

    // scrollTo, not fullScroll: fullScroll would move keyboard focus to the output text.
    private fun scrollToEnd() {
        b.consoleScroll.post { b.consoleScroll.scrollTo(0, b.consoleText.height) }
    }

    private fun keyboard() = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

    private fun copy() {
        if (text.isEmpty()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("output", recentText()))
        context.toast("Output copied")
    }

    private fun share() {
        if (text.isEmpty()) return
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, recentText())
        context.startActivity(Intent.createChooser(send, "Share output"))
    }

    /** Clipboard and share intents have a small size limit, so very long output keeps only its end. */
    private fun recentText() = text.toString().takeLast(100_000)

    private fun drag(header: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> header.parent.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_MOVE -> {
                val location = IntArray(2)
                b.workArea.getLocationOnScreen(location)
                val height = b.workArea.height
                if (height > 0) {
                    val percent = ((location[1] + height - event.rawY) / height * 100).toInt().coerceIn(15, 85)
                    settings.consolePercent = percent
                    applyShare(percent)
                }
            }
        }
        return true
    }

    private fun applyShare(percent: Int) {
        weight(b.consolePanel, percent.toFloat())
        weight(b.editor, (100 - percent).toFloat())
    }

    private fun weight(view: View, value: Float) {
        val params = view.layoutParams as LinearLayout.LayoutParams
        params.weight = value
        view.layoutParams = params
    }

    private companion object {
        const val INPUT_PERCENT = 55
    }
}
