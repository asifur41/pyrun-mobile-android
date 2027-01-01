package com.pyrun.mobile.runtime

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.os.RemoteException
import android.os.SystemClock
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Runs in android:process=":python". One run at a time. Never touches UI classes. */
class ExecutionService : Service() {

    private val messenger = Messenger(Handler(Looper.getMainLooper()) { msg -> onMessage(msg); true })
    private val worker = Executors.newSingleThreadExecutor()
    private val timers = Executors.newScheduledThreadPool(2)
    @Volatile private var client: Messenger? = null

    private class Session(val runId: Int, val input: InputChannel, val clock: RunClock)
    @Volatile private var session: Session? = null

    /** Python takes about a second to start: do it as soon as the process exists, not on the first Run. */
    override fun onCreate() {
        super.onCreate()
        worker.execute {
            try {
                startPython().getModule("runner")
            } catch (_: Throwable) {
                // The next run tries again and shows the error.
            }
        }
    }

    private fun startPython(): Python {
        if (!Python.isStarted()) Python.start(AndroidPlatform(applicationContext))
        return Python.getInstance()
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onDestroy() {
        worker.shutdownNow()
        timers.shutdownNow()
        super.onDestroy()
    }

    private fun onMessage(msg: Message) {
        when (msg.what) {
            Protocol.MSG_RUN -> startRun(msg)
            Protocol.MSG_INPUT -> session?.let {
                if (it.runId == msg.arg1) it.input.offer(msg.peekData()?.getString(Protocol.KEY_TEXT)) { it.clock.resume() }
            }
        }
    }

    private fun startRun(msg: Message) {
        val data = msg.data
        val runId = msg.arg1
        val code = data.getString(Protocol.KEY_CODE).orEmpty()
        val filename = data.getString(Protocol.KEY_FILENAME).orEmpty()
        val workdir = data.getString(Protocol.KEY_WORKDIR).orEmpty()
        val args = data.getStringArray(Protocol.KEY_ARGS) ?: emptyArray()
        client = msg.replyTo
        send(Protocol.MSG_STARTED, runId, Process.myPid())
        worker.execute { runScript(runId, code, filename, workdir, args) }
    }

    private fun runScript(runId: Int, code: String, filename: String, workdir: String, args: Array<String>) {
        val sink = OutputSink { stream, text -> send(Protocol.MSG_OUT, stream, runId, text) }
        var exitCode = 1
        val clock = RunClock { SystemClock.elapsedRealtime() }.also { it.start() }
        val input = InputChannel {
            sink.flush() // the prompt must be on screen before the input box appears
            clock.pause()
            send(Protocol.MSG_INPUT_REQUEST, runId, 0)
        }
        session = Session(runId, input, clock)
        try {
            val python = startPython()
            val baselineKb = Debug.getPss()
            val flusher = timers.scheduleWithFixedDelay(
                { sink.flush() }, Protocol.FLUSH_INTERVAL_MS, Protocol.FLUSH_INTERVAL_MS, TimeUnit.MILLISECONDS
            )
            val watchdog = timers.scheduleWithFixedDelay({
                val usedMb = (Debug.getPss() - baselineKb) / 1024
                if (usedMb > Protocol.MAX_MEMORY_MB) {
                    sink.write(Protocol.STREAM_STDERR, "\nMemoryError: exceeded ${Protocol.MAX_MEMORY_MB} MB limit\n")
                    sink.flush()
                    send(Protocol.MSG_DONE, runId, Protocol.RC_MEMORY)
                    Thread.sleep(100) // let the one-way Binder messages leave
                    Process.killProcess(Process.myPid())
                } else if (clock.activeMs() > Protocol.SERVICE_BACKSTOP_MS ||
                    clock.currentPauseMs() > Protocol.INPUT_IDLE_MS + Protocol.SERVICE_BACKSTOP_MS - Protocol.TIMEOUT_MS
                ) {
                    Process.killProcess(Process.myPid()) // client already gave up
                }
            }, Protocol.WATCHDOG_INTERVAL_MS, Protocol.WATCHDOG_INTERVAL_MS, TimeUnit.MILLISECONDS)
            try {
                exitCode = python
                    .getModule("runner")
                    .callAttr("run", code, filename, workdir, sink, input, args)
                    .toInt()
            } finally {
                flusher.cancel(false)
                watchdog.cancel(false)
            }
        } catch (t: Throwable) {
            sink.write(Protocol.STREAM_STDERR, "Internal error: ${t.message}\n")
        } finally {
            input.close()
            sink.flush()
        }
        send(Protocol.MSG_DONE, runId, exitCode)
    }

    private fun send(what: Int, arg1: Int, arg2: Int, text: String? = null) {
        val m = Message.obtain(null, what, arg1, arg2)
        if (text != null) m.data = Bundle().apply { putString(Protocol.KEY_TEXT, text) }
        try {
            client?.send(m)
        } catch (_: RemoteException) {
            // Client gone; nothing to do.
        }
    }
}
