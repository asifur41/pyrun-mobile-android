package com.pyrun.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.text.Editable
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import com.pyrun.mobile.R
import com.pyrun.mobile.databinding.ActivityCodeEditorBinding
import com.pyrun.mobile.files.ShareText
import com.pyrun.mobile.runtime.OutputCapture
import com.pyrun.mobile.runtime.PythonEngine
import com.pyrun.mobile.utils.themeColor

/** The output panel: text, copy/share/clear, error shortcut and the input() row. [PaneController] places it. */
class ConsoleController(
    private val b: ActivityCodeEditorBinding,
    private val panes: PaneController,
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

    val isShown: Boolean get() = panes.isConsoleOpen
    /** The text on screen, for sharing. */
    val content: String get() = text.toString()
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
    }

    fun show(visible: Boolean) = panes.showConsole(visible)

    /** Scrolls to the newest output if some arrived while the console was not on screen. */
    fun onShown() {
        if (panes.takeUnseenOutput()) scrollToEnd()
        // Coming to the output while a script waits: the keyboard is ready for the answer.
        if (panes.isFlip && panes.isConsoleOpen && isTakingInput) focusInput()
    }

    private fun focusInput() {
        b.inputText.requestFocus()
        // Posted: in Flip view the console may only just have become visible.
        b.inputText.post { keyboard().showSoftInput(b.inputText, InputMethodManager.SHOW_IMPLICIT) }
    }

    fun clear() {
        text.clear()
        hideErrorJump()
    }

    fun output(stream: PythonEngine.Stream, chunk: String) {
        capture.append(text, stream, chunk)
        panes.noteOutput()
        scrollToEnd()
    }

    fun system(message: String) {
        capture.appendSystem(text, message)
        panes.noteOutput()
        scrollToEnd()
    }

    fun showErrorJump(label: String, onClick: () -> Unit) {
        b.errorJump.text = label
        b.errorJump.setOnClickListener { onClick() }
        b.errorJump.visibility = View.VISIBLE
    }

    fun hideErrorJump() { b.errorJump.visibility = View.GONE }

    fun requestInput() {
        b.inputRow.visibility = View.VISIBLE
        setSendEnabled(true)
        panes.takingInput = true
        panes.showConsole(true, keepKeyboard = true)
        focusInput()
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
        panes.takingInput = false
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
        val shared = ShareText.scrubPaths(recentText(), context.packageName)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shared)
        context.startActivity(Intent.createChooser(send, "Share output"))
    }

    /** Clipboard and share intents have a small size limit, so very long output keeps only its end. */
    private fun recentText() = text.toString().takeLast(100_000)
}
