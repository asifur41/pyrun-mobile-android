package com.pyrun.mobile.editor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.Spannable
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.BackgroundColorSpan
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatEditText
import com.pyrun.mobile.R
import com.pyrun.mobile.utils.themeColor
import kotlin.math.abs
import kotlin.math.max

/** Monospace editor: line-number gutter, Python-aware auto-indent, bracket pairing, undo/redo and pinch zoom. */
class CodeEditorView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = androidx.appcompat.R.attr.editTextStyle
) : AppCompatEditText(context, attrs, defStyle) {

    var onCursorChanged: (() -> Unit)? = null
    var onHistoryChanged: (() -> Unit)? = null
    /** Called after a pinch gesture with the new text size in sp. */
    var onZoom: ((Float) -> Unit)? = null
    /** Called with each single character the user types or inserts from the symbol bar. */
    var onCharTyped: ((String) -> Unit)? = null

    /** The code font, used for the text and the line numbers. */
    var codeTypeface: Typeface = Typeface.MONOSPACE
        set(value) {
            field = value
            typeface = value
            if (!ready) return
            numberPaint.typeface = value
            gutterWidth = -1 // another font, another digit width
            updateGutter()
            invalidate()
        }

    var autoIndent = true
    var autoPair = true
    var history = UndoRedo()
        private set

    var showLineNumbers = true
        set(value) { field = value; updateGutter(); invalidate() }

    var wordWrap = false
        set(value) {
            field = value
            setHorizontallyScrolling(!value)
            if (value) scrollTo(0, scrollY)
            requestLayout()
            invalidate()
        }

    var fontSp = 14f
        set(value) {
            field = value.coerceIn(MIN_SP, MAX_SP)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, field)
            updateGutter()
        }

    private val density = resources.displayMetrics.density
    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gutterBg = Paint().apply { color = context.themeColor(R.attr.pyGutterBg) }
    private val divider = Paint().apply { color = context.themeColor(R.attr.pyDivider); strokeWidth = density }
    private val linePaint = Paint().apply { color = context.themeColor(R.attr.pyLineHighlight) }
    private var gutterWidth = -1
    private var ready = false // text callbacks fire inside the super constructor, before fields exist

    /** True while the app itself changes the text: no auto-indent or pairing then. */
    private var programmatic = false
    private var recording = true
    private var typed: TextEdit? = null
    private var removedText = ""

    private class MarkSpan(color: Int) : BackgroundColorSpan(color)

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val next = (fontSp * detector.scaleFactor).coerceIn(MIN_SP, MAX_SP)
            if (abs(next - fontSp) >= 0.1f) fontSp = next
            return true
        }
        override fun onScaleEnd(detector: ScaleGestureDetector) { onZoom?.invoke(fontSp) }
    })
    private var multiTouch = false

    init {
        typeface = Typeface.MONOSPACE
        setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp)
        gravity = Gravity.TOP or Gravity.START
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        // After inputType: setting inputType can reset the scrolling mode.
        setHorizontallyScrolling(true)
        setBackgroundColor(context.themeColor(R.attr.pyEditorBg))
        setTextColor(context.themeColor(R.attr.pyEditorFg))
        highlightColor = context.themeColor(R.attr.pySelection)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            textCursorDrawable = GradientDrawable().apply {
                setColor(context.themeColor(R.attr.pyCursor))
                setSize((2 * density).toInt(), 0)
            }
        }
        filters = arrayOf(AutoIndentFilter())
        numberPaint.color = context.themeColor(R.attr.pyGutterFg)
        numberPaint.typeface = Typeface.MONOSPACE
        numberPaint.textAlign = Paint.Align.RIGHT
        addTextChangedListener(Recorder())
        ready = true
        updateGutter()
    }

    // ---------- document ----------

    /** Shows another document. The load itself is not an undo step. */
    fun load(source: String, undo: UndoRedo, selection: Int = 0) {
        programmatic = true
        recording = false
        history = undo
        history.seal()
        setText(source)
        setSelection(selection.coerceIn(0, length()))
        recording = true
        programmatic = false
        onHistoryChanged?.invoke()
    }

    /** An edit made by the app on the user's behalf. It is one undo step. */
    fun apply(edit: TextEdit) {
        val e = text ?: return
        history.seal()
        programmatic = true
        e.replace(edit.start, edit.end, edit.text)
        programmatic = false
        history.seal()
        setSelection(edit.selStart.coerceIn(0, e.length), edit.selEnd.coerceIn(0, e.length))
    }

    /** Replaces the whole document with [updated] as one undo step, keeping the cursor close to where it was. */
    fun replaceDocument(updated: String) {
        val old = text?.toString() ?: return
        val edit = TextEdit.diff(old, updated) ?: return
        val cursor = selectionStart.coerceAtLeast(0).coerceAtMost(updated.length)
        apply(edit.copy(selStart = cursor, selEnd = cursor))
    }

    fun undo() = replay(history.undo())
    fun redo() = replay(history.redo())

    private fun replay(edits: List<TextEdit>) {
        val e = text ?: return
        if (edits.isEmpty()) return
        programmatic = true
        recording = false
        var cursor = 0
        for (edit in edits) {
            if (edit.end > e.length) break
            e.replace(edit.start, edit.end, edit.text)
            cursor = edit.selStart
        }
        recording = true
        programmatic = false
        setSelection(cursor.coerceIn(0, e.length))
        onHistoryChanged?.invoke()
    }

    /** Inserts as if the user typed it (symbol bar). */
    fun insertAtCursor(s: String) {
        val e = text ?: return
        val a = max(0, selectionStart)
        val b = max(0, selectionEnd)
        e.replace(minOf(a, b), maxOf(a, b), s)
    }

    // ---------- navigation and marks ----------

    fun goToLine(line: Int, mark: Boolean = false) {
        val start = EditOps.lineStart(text ?: return, line)
        requestFocus()
        setSelection(start)
        if (mark) {
            val end = text!!.indexOf('\n', start).let { if (it < 0) length() else it }
            markRange(start, end, context.themeColor(R.attr.pyErrorMark))
        }
        post { bringPointIntoView(start) }
    }

    fun markRange(start: Int, end: Int, color: Int) {
        val e = text ?: return
        clearMarks()
        if (start in 0..end && end <= e.length) e.setSpan(MarkSpan(color), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    fun clearMarks() {
        val e = text ?: return
        e.getSpans(0, e.length, MarkSpan::class.java).forEach { e.removeSpan(it) }
    }

    // ---------- Android callbacks ----------

    override fun onTextChanged(text: CharSequence?, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        if (ready) updateGutter()
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        if (!ready) return
        invalidate() // the current-line highlight moves with the cursor
        onCursorChanged?.invoke()
    }

    /** Route the system's Undo/Redo menu items and Ctrl+Z to our history. */
    override fun onTextContextMenuItem(id: Int): Boolean = when (id) {
        android.R.id.undo -> { undo(); true }
        android.R.id.redo -> { redo(); true }
        else -> super.onTextContextMenuItem(id)
    }

    override fun onKeyShortcut(keyCode: Int, event: KeyEvent): Boolean = when {
        keyCode == KeyEvent.KEYCODE_Z && event.isShiftPressed -> { redo(); true }
        keyCode == KeyEvent.KEYCODE_Z -> { undo(); true }
        keyCode == KeyEvent.KEYCODE_Y -> { redo(); true }
        else -> super.onKeyShortcut(keyCode, event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_DOWN) multiTouch = false
        if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN && !multiTouch) {
            multiTouch = true
            parent?.requestDisallowInterceptTouchEvent(true)
            val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
            super.onTouchEvent(cancel) // stop scrolling and text selection
            cancel.recycle()
        }
        return if (multiTouch) true else super.onTouchEvent(event)
    }

    private fun updateGutter() {
        if (!ready) return
        numberPaint.textSize = textSize
        val width = if (!showLineNumbers) 0 else {
            val lines = (text?.count { it == '\n' } ?: 0) + 1
            val digits = max(3, lines.toString().length)
            (numberPaint.measureText("0") * digits + 16 * density).toInt()
        }
        if (width != gutterWidth) {
            gutterWidth = width
            setPadding(width + (6 * density).toInt(), (8 * density).toInt(), (16 * density).toInt(), (8 * density).toInt())
        }
    }

    /** Shades the line of code holding the cursor, all of its screen lines when it wraps. Drawn under the text. */
    private fun drawCurrentLine(canvas: Canvas) {
        val l = layout ?: return
        val source = text ?: return
        val cursor = selectionStart
        if (cursor < 0 || cursor != selectionEnd || cursor > source.length) return
        var first = l.getLineForOffset(cursor)
        var last = first
        while (first > 0 && source[l.getLineStart(first) - 1] != '\n') first--
        while (last < l.lineCount - 1 && l.getLineEnd(last).let { it in 1..source.length && source[it - 1] != '\n' }) last++
        canvas.drawRect(
            scrollX.toFloat(), (l.getLineTop(first) + totalPaddingTop).toFloat(),
            (scrollX + width).toFloat(), (l.getLineBottom(last) + totalPaddingTop).toFloat(), linePaint
        )
    }

    override fun onDraw(canvas: Canvas) {
        drawCurrentLine(canvas)
        super.onDraw(canvas)
        if (!showLineNumbers) return
        val l = layout ?: return
        val source = text ?: return
        val left = scrollX.toFloat()
        val top = scrollY.toFloat()
        val bottom = (scrollY + height).toFloat()
        canvas.drawRect(left, top, left + gutterWidth, bottom, gutterBg)
        canvas.drawLine(left + gutterWidth, top, left + gutterWidth, bottom, divider)
        val first = l.getLineForVertical(scrollY)
        val last = l.getLineForVertical(scrollY + height)
        val x = left + gutterWidth - 8 * density
        // With word wrap one line of code can cover several screen lines; only its first one is numbered.
        var number = EditOps.lineNumber(source, l.getLineStart(first))
        for (i in first..last) {
            val start = l.getLineStart(i)
            val startsLine = start == 0 || source[start - 1] == '\n'
            if (startsLine) {
                canvas.drawText(number.toString(), x, (l.getLineBaseline(i) + totalPaddingTop).toFloat(), numberPaint)
            }
            if (l.getLineEnd(i).let { it > 0 && it <= source.length && source[it - 1] == '\n' }) number++
        }
    }

    /** Records every change for undo, then adds closing brackets after what the user typed. */
    private inner class Recorder : TextWatcher {
        override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
            removedText = s.substring(start, start + count)
        }

        override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
            val inserted = s.substring(start, start + count)
            // Keyboards often replace a whole word to add one letter; keep only the part that changed.
            val change = TextEdit.diff(removedText, inserted) ?: return
            val at = start + change.start
            val removed = removedText.substring(change.start, change.end)
            if (recording) history.record(at, removed, change.text)
            typed = if (!programmatic && removed.isEmpty()) TextEdit(at, at, change.text, at) else null
        }

        override fun afterTextChanged(s: Editable) {
            clearMarks()
            val change = typed
            typed = null
            if (change != null) {
                if (change.text.length == 1) onCharTyped?.invoke(change.text)
                assist(s, change)
            }
            onHistoryChanged?.invoke()
        }
    }

    private fun assist(s: Editable, change: TextEdit) {
        val followUp: TextEdit? = when {
            change.text.length == 1 && change.text != "\n" && autoPair ->
                EditOps.autoPair(s.toString(), change.start, change.text[0])
            change.text.startsWith("\n") && autoIndent -> splitBrackets(s, change)
            else -> null
        }
        if (followUp == null) return
        history.joinNext()
        programmatic = true
        s.replace(followUp.start, followUp.end, followUp.text)
        programmatic = false
        setSelection(followUp.selStart.coerceIn(0, s.length))
    }

    /** Enter between "[" and "]" puts the closing bracket on its own line. */
    private fun splitBrackets(s: Editable, change: TextEdit): TextEdit? {
        val at = change.start
        val end = at + change.text.length
        val open = s.getOrNull(at - 1) ?: return null
        val close = s.getOrNull(end) ?: return null
        val pair = "([{".indexOf(open)
        if (pair < 0 || ")]}"[pair] != close) return null
        val indent = change.text.drop(1).removeSuffix(EditOps.INDENT)
        return TextEdit(end, end, "\n$indent", end)
    }

    private inner class AutoIndentFilter : InputFilter {
        override fun filter(source: CharSequence, start: Int, end: Int, dest: Spanned, dstart: Int, dend: Int): CharSequence? {
            if (programmatic || !autoIndent || end - start != 1 || source[start] != '\n') return null
            return EditOps.newlineIndent(dest.subSequence(0, dstart).toString())
        }
    }

    companion object {
        const val MIN_SP = 10f
        const val MAX_SP = 30f
    }
}
