package com.pyrun.mobile.ui

import android.content.Context
import android.transition.Slide
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import com.pyrun.mobile.R
import com.pyrun.mobile.databinding.ActivityCodeEditorBinding
import com.pyrun.mobile.settings.EditorSettings

/**
 * Places the editor and the console. Split view shows them together with a draggable console title; Flip view
 * shows one at a time: the output slides in as its own screen, left with Back or a sideways swipe.
 */
class PaneController(
    private val b: ActivityCodeEditorBinding,
    private val settings: EditorSettings,
    private val onPaneChanged: () -> Unit
) {
    private val context: Context = b.root.context
    private val density = context.resources.displayMetrics.density

    /** In Split view: the console is on screen. In Flip view: it is the pane on screen. */
    var isConsoleOpen = false
        private set
    val isFlip: Boolean get() = settings.layoutMode == EditorSettings.LAYOUT_FLIP
    val isCodeVisible: Boolean get() = !(isFlip && isConsoleOpen)

    /** True while the input() row is up: the console then needs more room. */
    var takingInput = false
        set(value) { field = value; applySizes() }

    /** Output arrived while the console was not on screen. */
    private var unseenOutput = false

    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var tracking: View? = null
    private var couldScrollLeft = false
    private var couldScrollRight = false

    init {
        b.consoleBack.setOnClickListener { showConsole(false) }
        b.consoleHeader.setOnTouchListener { header, event -> drag(header, event) }
        // The keyboard and rotation change the height, and with it what the minimum sizes allow.
        b.workArea.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) refresh()
        }
        apply()
    }

    fun showConsole(show: Boolean, keepKeyboard: Boolean = false) {
        val switching = isFlip && show != isConsoleOpen
        isConsoleOpen = show
        // The keyboard belongs to the pane being left.
        // While a script waits for input the keyboard stays with the output: the input box takes it over.
        if (switching && !keepKeyboard && !(show && takingInput)) {
            (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(b.root.windowToken, 0)
        }
        if (switching) slideNextChange()
        apply()
        onPaneChanged()
    }

    /** Call just before switching: the code moves out to the left as the output comes in from the right, and back. */
    private fun slideNextChange() {
        if (!b.workArea.isLaidOut) return
        TransitionManager.endTransitions(b.workArea)
        TransitionManager.beginDelayedTransition(
            b.workArea,
            TransitionSet()
                .addTransition(Slide(Gravity.LEFT).addTarget(b.editorPane))
                .addTransition(Slide(Gravity.RIGHT).addTarget(b.consolePanel))
                .setDuration(SLIDE_MS)
                .setInterpolator(DecelerateInterpolator())
        )
    }

    /** @return true (once) if the console has output the user has not seen. */
    fun takeUnseenOutput(): Boolean = (unseenOutput && isConsoleOpen).also { if (it) unseenOutput = false }

    fun noteOutput() {
        if (!isConsoleOpen) unseenOutput = true
    }

    /** Re-reads the layout setting and puts both panes where they belong. */
    fun apply() {
        b.editorPane.visibility = if (isCodeVisible) View.VISIBLE else View.GONE
        b.consolePanel.visibility = if (isConsoleOpen) View.VISIBLE else View.GONE
        styleHeaders()
        applySizes()
    }

    /** Call when something inside the editor pane changed height (find bar, symbol bar). */
    fun refresh() {
        b.workArea.post { applySizes() }
    }

    private fun applySizes() {
        if (isFlip) {
            weight(b.editorPane, 1f)
            weight(b.consolePanel, 1f)
            return
        }
        val wanted = if (takingInput) maxOf(settings.consolePercent, INPUT_PERCENT) else settings.consolePercent
        val percent = clamp(wanted)
        weight(b.consolePanel, percent.toFloat())
        weight(b.editorPane, (100 - percent).toFloat())
    }

    private fun clamp(wanted: Int): Int {
        fun heightOf(v: View) = if (v.visibility == View.VISIBLE) v.height else 0
        val minEditor = dp(MIN_EDITOR_DP) + heightOf(b.findBar.root) + heightOf(b.quickScroll) +
            heightOf(b.symbolScroll) + heightOf(b.statusBar) + heightOf(b.codeHeader)
        val minConsole = dp(if (takingInput) MIN_CONSOLE_INPUT_DP else MIN_CONSOLE_DP)
        return PaneMath.consolePercent(wanted, b.workArea.height, minEditor, minConsole)
    }

    private fun drag(header: View, event: MotionEvent): Boolean {
        if (isFlip) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> header.parent.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_MOVE -> {
                val location = IntArray(2)
                b.workArea.getLocationOnScreen(location)
                val height = b.workArea.height
                if (height > 0) {
                    val percent = ((location[1] + height - event.rawY) / height * 100).toInt()
                    // Stored as dragged but clamped to what fits now, so it comes back when there is room.
                    settings.consolePercent = clamp(percent)
                    weight(b.consolePanel, settings.consolePercent.toFloat())
                    weight(b.editorPane, (100 - settings.consolePercent).toFloat())
                }
            }
        }
        return true
    }

    // ---------- Flip view ----------

    /** In Flip view the output has its own header: Back, then Output. */
    private fun styleHeaders() {
        b.consoleBack.visibility = if (isFlip) View.VISIBLE else View.GONE
        b.consoleClose.visibility = if (isFlip) View.GONE else View.VISIBLE
        b.consoleTitle.setText(if (isFlip) R.string.output else R.string.console)
        b.consoleTitle.gravity = if (isFlip) Gravity.CENTER else Gravity.START
        b.consoleTitle.contentDescription =
            context.getString(if (isFlip) R.string.output else R.string.resize_console)
    }

    /**
     * Watches touches without taking them: the activity calls this after its normal dispatch. A quick sideways
     * swipe over the code or the output switches panes.
     */
    fun observeTouch(event: MotionEvent) {
        if (!isFlip) return
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val target = if (isConsoleOpen) b.consoleScroll else b.editor
                tracking = target.takeIf { contains(it, event) && !b.editor.hasSelection() }
                tracking?.let {
                    // In the console the text itself wraps, so nothing there scrolls sideways.
                    couldScrollLeft = it.canScrollHorizontally(-1)
                    couldScrollRight = it.canScrollHorizontally(1)
                }
                downX = event.rawX
                downY = event.rawY
                downTime = event.eventTime
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> tracking = null
            MotionEvent.ACTION_UP -> {
                if (tracking == null) return
                tracking = null
                val swipe = PaneMath.swipe(
                    event.rawX - downX, event.rawY - downY, event.eventTime - downTime,
                    dp(SWIPE_DP).toFloat(), couldScrollLeft, couldScrollRight
                )
                if (swipe == PaneMath.Swipe.TO_OUTPUT && !isConsoleOpen) showConsole(true)
                else if (swipe == PaneMath.Swipe.TO_CODE && isConsoleOpen) showConsole(false)
            }
        }
    }

    private fun contains(view: View, event: MotionEvent): Boolean {
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        return event.rawX >= location[0] && event.rawX < location[0] + view.width &&
            event.rawY >= location[1] && event.rawY < location[1] + view.height
    }

    private fun weight(view: View, value: Float) {
        val params = view.layoutParams as LinearLayout.LayoutParams
        if (params.weight == value) return
        params.weight = value
        view.layoutParams = params
    }

    private fun dp(value: Int) = (value * density).toInt()

    private companion object {
        const val INPUT_PERCENT = 55
        const val MIN_EDITOR_DP = 96
        const val MIN_CONSOLE_DP = 96
        const val MIN_CONSOLE_INPUT_DP = 120
        const val SLIDE_MS = 250L
        const val SWIPE_DP = 72
    }
}
