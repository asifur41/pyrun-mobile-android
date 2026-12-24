package com.pyrun.mobile.runtime

import android.os.Handler
import android.os.SystemClock

/**
 * Stops a run after [timeoutMs] of running time. While the script waits for input the countdown is paused and
 * a separate, much longer idle limit applies instead.
 */
class TimeoutGuard(
    private val handler: Handler,
    private val timeoutMs: Long,
    private val idleLimitMs: Long,
    private val onTimeout: () -> Unit,
    private val onIdle: () -> Unit
) {
    private val clock = RunClock { SystemClock.elapsedRealtime() }
    private val task = Runnable { onTimeout() }
    private val idleTask = Runnable { onIdle() }

    fun start() {
        clock.start()
        handler.postDelayed(task, timeoutMs)
    }

    fun pause() {
        clock.pause()
        handler.removeCallbacks(task)
        handler.removeCallbacks(idleTask)
        handler.postDelayed(idleTask, idleLimitMs)
    }

    fun resume() {
        handler.removeCallbacks(idleTask)
        handler.removeCallbacks(task)
        clock.resume()
        handler.postDelayed(task, (timeoutMs - clock.activeMs()).coerceAtLeast(0))
    }

    fun activeMs(): Long = clock.activeMs()

    fun cancel() {
        handler.removeCallbacks(task)
        handler.removeCallbacks(idleTask)
    }
}
