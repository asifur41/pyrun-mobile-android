package com.pyrun.mobile.ui

/** Size and gesture rules for Split and Flip view. Plain Kotlin so it can be tested on the JVM. */
object PaneMath {
    const val MIN_PERCENT = 15
    const val MAX_PERCENT = 85

    /**
     * Below this height there is only room for one row of symbol buttons and no status line. A phone held upright
     * with the keyboard open is normally above it (about 415 dp on a 360 x 800 dp screen); landscape is below.
     */
    const val CRAMPED_BELOW_DP = 340f

    /** A height of 0 means the screen has not been laid out yet. */
    fun isCramped(heightDp: Float): Boolean = heightDp > 0 && heightDp < CRAMPED_BELOW_DP

    /** A horizontal swipe must be quicker than a long press, so it never starts a text selection. */
    const val MAX_SWIPE_MS = 350L

    /**
     * The console's share of the split, in percent: [requested], moved as needed so that both panes keep their
     * minimum size. When the space is too small for both (keyboard open in landscape) they share the shortage.
     */
    fun consolePercent(requested: Int, availablePx: Int, minEditorPx: Int, minConsolePx: Int): Int {
        val wanted = requested.coerceIn(MIN_PERCENT, MAX_PERCENT)
        if (availablePx <= 0) return wanted
        val needed = minEditorPx + minConsolePx
        if (needed >= availablePx) return if (needed == 0) wanted else 100 * minConsolePx / needed
        val low = (100 * minConsolePx + availablePx - 1) / availablePx
        val high = 100 * (availablePx - minEditorPx) / availablePx
        val from = maxOf(MIN_PERCENT, low)
        val to = minOf(MAX_PERCENT, high)
        return wanted.coerceIn(minOf(from, to), maxOf(from, to))
    }

    enum class Swipe { NONE, TO_CODE, TO_OUTPUT }

    /**
     * Decides whether a one-finger gesture switches panes in Flip view. [canScrollLeft] / [canScrollRight] say
     * whether the text under the finger could still scroll that way when the gesture began; if it could, the
     * gesture belongs to the text.
     */
    fun swipe(
        dx: Float, dy: Float, durationMs: Long, minDistancePx: Float,
        canScrollLeft: Boolean, canScrollRight: Boolean
    ): Swipe {
        if (durationMs > MAX_SWIPE_MS || kotlin.math.abs(dx) < minDistancePx) return Swipe.NONE
        if (kotlin.math.abs(dx) < 2 * kotlin.math.abs(dy)) return Swipe.NONE
        // A finger moving left pulls in what is on the right.
        return if (dx < 0) {
            if (canScrollRight) Swipe.NONE else Swipe.TO_OUTPUT
        } else {
            if (canScrollLeft) Swipe.NONE else Swipe.TO_CODE
        }
    }
}
