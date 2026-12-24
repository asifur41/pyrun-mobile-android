package com.pyrun.mobile

import com.pyrun.mobile.runtime.InputChannel
import com.pyrun.mobile.runtime.RunClock
import com.pyrun.mobile.runtime.Tracebacks
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class RunClockTest {
    @Test fun `waiting for input is not counted`() {
        var now = 0L
        val clock = RunClock { now }
        clock.start()
        now = 10; clock.pause()
        now = 100_000
        assertEquals(10L, clock.activeMs())
        assertEquals(99_990L, clock.currentPauseMs())
        clock.resume(); now += 5
        assertEquals(15L, clock.activeMs())
        assertEquals(0L, clock.currentPauseMs())
    }
}

class InputChannelTest {
    private fun read(channel: InputChannel): Pair<CountDownLatch, Array<String?>> {
        val done = CountDownLatch(1)
        val result = arrayOf<String?>("unset")
        thread { result[0] = channel.readLine(); done.countDown() }
        return done to result
    }

    @Test fun `delivers a line only when asked`() {
        val asked = CountDownLatch(1)
        val channel = InputChannel { asked.countDown() }
        assertFalse(channel.offer("early"))
        val (done, result) = read(channel)
        assertTrue(asked.await(5, TimeUnit.SECONDS))
        assertTrue(channel.offer("hello"))
        assertFalse(channel.offer("twice"))
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals("hello", result[0])
    }

    @Test fun `close releases a blocked reader and later reads`() {
        val asked = CountDownLatch(1)
        val channel = InputChannel { asked.countDown() }
        val (done, result) = read(channel)
        assertTrue(asked.await(5, TimeUnit.SECONDS))
        channel.close()
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertNull(result[0])
        assertNull(channel.readLine())
    }
}

class TracebacksTest {
    private val error = """
        Traceback (most recent call last):
          File "main.py", line 3, in <module>
          File "/data/user/0/com.pyrun.mobile/files/projects/p/helper.py", line 7, in f
          File "/data/data/x/chaquopy/stdlib/main.py", line 99, in g
        ValueError: nope
    """.trimIndent()

    @Test fun `picks the deepest frame in the project`() {
        assertEquals(Tracebacks.Location("helper.py", 7), Tracebacks.locate(error, "p", listOf("main.py", "helper.py")))
        assertEquals(Tracebacks.Location("main.py", 3), Tracebacks.locate(error, "p", listOf("main.py")))
        assertNull(Tracebacks.locate("boom", "p", listOf("main.py")))
    }
    @Test fun `hint follows the last error type`() {
        assertTrue(Tracebacks.hint(error)!!.contains("int()"))
        assertNull(Tracebacks.hint("something else"))
    }
}
