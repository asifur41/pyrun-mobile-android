package com.pyrun.mobile.runtime

import java.util.concurrent.LinkedBlockingQueue

/**
 * Hands typed lines from the UI process to a script blocked in input(). Lives in the :python process.
 * IMPORTANT: [readLine] is invoked reflectively from Python (runner.py); keep this class in proguard-rules.pro.
 */
class InputChannel(private val onRequest: () -> Unit) {
    private class Reply(val text: String?)

    private val replies = LinkedBlockingQueue<Reply>()
    private val readLock = Any()
    private val stateLock = Any()
    private var waiting = false
    private var closed = false

    /** Blocks until the user answers. @return the line without a newline, or null for end of input. */
    fun readLine(): String? {
        synchronized(readLock) {
            synchronized(stateLock) {
                if (closed) return null
                waiting = true
            }
            onRequest()
            return replies.take().text
        }
    }

    /**
     * [beforeRelease] runs before the reader wakes, so it cannot race with the reader's next request.
     * @return false if nothing was waiting for input (a late or duplicate message).
     */
    fun offer(text: String?, beforeRelease: () -> Unit = {}): Boolean = synchronized(stateLock) {
        if (!waiting) return false
        waiting = false
        beforeRelease()
        replies.put(Reply(text))
        true
    }

    /** Ends input for good, releasing a reader that is still blocked (e.g. a leftover background thread). */
    fun close() = synchronized(stateLock) {
        closed = true
        if (waiting) {
            waiting = false
            replies.put(Reply(null))
        }
    }
}
