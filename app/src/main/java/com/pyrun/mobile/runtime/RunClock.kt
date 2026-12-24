package com.pyrun.mobile.runtime

/** Measures how long a script has been running, not counting the time it spends waiting for the user. */
class RunClock(private val now: () -> Long) {
    private var startedAt = -1L
    private var pausedAt = -1L
    private var pausedTotal = 0L

    @Synchronized fun start() { startedAt = now(); pausedAt = -1L; pausedTotal = 0L }
    @Synchronized fun pause() { if (startedAt >= 0 && pausedAt < 0) pausedAt = now() }
    @Synchronized fun resume() {
        if (pausedAt < 0) return
        pausedTotal += now() - pausedAt
        pausedAt = -1L
    }

    /** Time spent running so far. */
    @Synchronized fun activeMs(): Long {
        if (startedAt < 0) return 0L
        val end = if (pausedAt >= 0) pausedAt else now()
        return end - startedAt - pausedTotal
    }

    /** Length of the current pause, or 0 if running. */
    @Synchronized fun currentPauseMs(): Long = if (pausedAt < 0) 0L else now() - pausedAt
}
