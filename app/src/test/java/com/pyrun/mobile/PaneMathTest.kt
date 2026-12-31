package com.pyrun.mobile

import com.pyrun.mobile.ui.PaneMath
import com.pyrun.mobile.ui.PaneMath.Swipe
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PaneMathTest {
    @Test fun `a roomy screen keeps the chosen share`() {
        assertEquals(38, PaneMath.consolePercent(38, 2000, 200, 200))
        assertEquals(85, PaneMath.consolePercent(99, 2000, 200, 200))
        assertEquals(15, PaneMath.consolePercent(1, 2000, 200, 200))
    }

    @Test fun `both panes keep their minimum size`() {
        assertEquals(40, PaneMath.consolePercent(15, 500, 200, 200))
        assertEquals(60, PaneMath.consolePercent(85, 500, 200, 200))
    }

    @Test fun `too little room is shared in proportion`() {
        assertEquals(50, PaneMath.consolePercent(38, 300, 200, 200))
        assertEquals(25, PaneMath.consolePercent(38, 300, 300, 100))
    }

    @Test fun `before layout the choice is only bounded`() {
        assertEquals(38, PaneMath.consolePercent(38, 0, 200, 200))
    }

    @Test fun `an upright phone with the keyboard open keeps both symbol rows`() {
        assertFalse(PaneMath.isCramped(415f)) // 360 x 800 dp with the keyboard up
        assertFalse(PaneMath.isCramped(720f))
        assertTrue(PaneMath.isCramped(312f)) // landscape
        assertTrue(PaneMath.isCramped(136f)) // landscape with the keyboard up
        assertFalse(PaneMath.isCramped(0f)) // not laid out yet
    }

    private fun swipe(dx: Float, dy: Float = 0f, ms: Long = 150, left: Boolean = false, right: Boolean = false) =
        PaneMath.swipe(dx, dy, ms, 100f, left, right)

    @Test fun `a quick sideways swipe switches panes`() {
        assertEquals(Swipe.TO_OUTPUT, swipe(-200f))
        assertEquals(Swipe.TO_CODE, swipe(200f))
    }

    @Test fun `short, slow or slanted gestures do not`() {
        assertEquals(Swipe.NONE, swipe(-50f))
        assertEquals(Swipe.NONE, swipe(-200f, ms = 600))
        assertEquals(Swipe.NONE, swipe(-200f, dy = 150f))
    }

    @Test fun `long lines scroll before the pane switches`() {
        assertEquals(Swipe.NONE, swipe(-200f, right = true))
        assertEquals(Swipe.TO_OUTPUT, swipe(-200f, left = true))
        assertEquals(Swipe.NONE, swipe(200f, left = true))
    }
}
