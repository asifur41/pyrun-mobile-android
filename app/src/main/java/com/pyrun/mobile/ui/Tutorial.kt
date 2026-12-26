package com.pyrun.mobile.ui

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.TextView
import com.pyrun.mobile.R
import com.pyrun.mobile.databinding.DialogTutorialBinding
import com.pyrun.mobile.utils.themeColor

/**
 * A full-screen, page-by-page guide: shown on the first start and again from Settings. Buttons, swipes and the
 * Back key move between pages.
 */
class Tutorial(
    activity: Activity,
    themeStyle: Int,
    /** Offered on the last page when not null. */
    private val onSamples: (() -> Unit)?,
    private val onClosed: () -> Unit
) {
    private val dialog = Dialog(activity, themeStyle)
    private val context: Context = dialog.context
    private val b = DialogTutorialBinding.inflate(dialog.layoutInflater)
    private val density = context.resources.displayMetrics.density
    private val pages = TutorialPages.ALL
    private var page = 0

    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L

    fun show() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(b.root)
        b.tutorialSkip.setOnClickListener { dialog.dismiss() }
        b.tutorialBack.setOnClickListener { go(page - 1) }
        b.tutorialNext.setOnClickListener { if (page == pages.lastIndex) dialog.dismiss() else go(page + 1) }
        b.tutorialSamples.setOnClickListener {
            dialog.dismiss()
            onSamples?.invoke()
        }
        // Watches for a sideways swipe; the page still scrolls up and down as usual.
        b.tutorialScroll.setOnTouchListener { _, event ->
            swipe(event)
            false
        }
        dialog.setOnKeyListener { _, key, event ->
            if (key != KeyEvent.KEYCODE_BACK || page == 0) return@setOnKeyListener false
            if (event.action == KeyEvent.ACTION_UP) go(page - 1)
            true
        }
        dialog.setOnDismissListener { onClosed() }
        go(0)
        dialog.show()
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    private fun swipe(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                downTime = event.eventTime
            }
            MotionEvent.ACTION_UP -> {
                val swiped = PaneMath.swipe(
                    event.rawX - downX, event.rawY - downY, event.eventTime - downTime,
                    SWIPE_DP * density, canScrollLeft = false, canScrollRight = false
                )
                // A swipe to the left brings the next page, like turning to the output in Flip view.
                if (swiped == PaneMath.Swipe.TO_OUTPUT) go(page + 1)
                else if (swiped == PaneMath.Swipe.TO_CODE) go(page - 1)
            }
        }
    }

    private fun go(target: Int) {
        page = target.coerceIn(pages.indices)
        val content = pages[page]
        b.tutorialStep.text = "${page + 1} of ${pages.size}"
        b.tutorialIcon.text = content.icon
        b.tutorialTitle.text = content.title
        b.tutorialPoints.removeAllViews()
        for (point in content.points) b.tutorialPoints.addView(pointView(point))
        b.tutorialDots.text = pages.indices.joinToString(" ") { if (it == page) "●" else "○" }

        val last = page == pages.lastIndex
        b.tutorialBack.visibility = if (page == 0) View.INVISIBLE else View.VISIBLE
        b.tutorialSkip.visibility = if (last) View.INVISIBLE else View.VISIBLE
        b.tutorialSamples.visibility = if (last && onSamples != null) View.VISIBLE else View.GONE
        b.tutorialNext.setText(if (last) R.string.start else R.string.next_page)
        b.tutorialScroll.scrollTo(0, 0)
    }

    private fun pointView(value: String) = TextView(context).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        setTextColor(context.themeColor(R.attr.pyEditorFg))
        typeface = Typeface.DEFAULT
        gravity = Gravity.START
        val pad = (14 * density).toInt()
        setPadding(pad, pad, pad, pad)
        setBackgroundResource(R.drawable.bg_card)
        layoutParams = ViewGroup.MarginLayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = (10 * density).toInt() }
    }

    private companion object {
        const val SWIPE_DP = 64
    }
}
