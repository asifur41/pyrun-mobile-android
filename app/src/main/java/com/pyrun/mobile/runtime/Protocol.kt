package com.pyrun.mobile.runtime

/** Constants shared by the UI process and the :python worker process. */
object Protocol {
    // client -> service. arg1 = runId. data = {KEY_CODE, KEY_FILENAME, KEY_WORKDIR, KEY_ARGS}. replyTo = client messenger.
    const val MSG_RUN = 1
    // service -> client. arg1 = runId, arg2 = worker pid.
    const val MSG_STARTED = 2
    // service -> client. arg1 = stream (STREAM_*), arg2 = runId, data = {KEY_TEXT}.
    const val MSG_OUT = 3
    // service -> client. arg1 = runId, arg2 = exit code (0 ok, RC_MEMORY, or Python exit code).
    const val MSG_DONE = 4
    // service -> client. arg1 = runId. The script is blocked in input().
    const val MSG_INPUT_REQUEST = 5
    // client -> service. arg1 = runId. data = {KEY_TEXT}; a missing KEY_TEXT means end of input.
    const val MSG_INPUT = 6

    const val KEY_CODE = "code"
    const val KEY_FILENAME = "filename"
    const val KEY_WORKDIR = "workdir"
    const val KEY_TEXT = "text"
    const val KEY_ARGS = "args" // string array: sys.argv[1:]

    const val STREAM_STDOUT = 0
    const val STREAM_STDERR = 1

    const val RC_MEMORY = -2

    const val TIMEOUT_MS = 30_000L          // hard limit on running time per run; waiting in input() is not counted
    const val INPUT_IDLE_MS = 300_000L      // a run waiting this long for one answer is stopped
    const val MAX_INPUT_CHARS = 10_000      // one typed line; keeps the Binder message small
    const val SERVICE_BACKSTOP_MS = 35_000L // service kills itself if the client never did
    const val MAX_MEMORY_MB = 150           // PSS growth above post-init baseline
    const val MAX_OUTPUT_CHARS = 1_000_000  // output beyond this is dropped
    const val WATCHDOG_INTERVAL_MS = 500L
    const val FLUSH_INTERVAL_MS = 50L
}
