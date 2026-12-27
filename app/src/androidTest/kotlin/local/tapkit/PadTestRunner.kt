package local.tapkit

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.widget.FrameLayout

/** Sends events only to a detached practice pad. No system input or screen capture. */
class PadTestRunner : Instrumentation() {
    private lateinit var pad: PracticePad

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val result = Bundle()
        val outcome = runCatching { testPad() }
        result.putString("status", outcome.exceptionOrNull()?.toString()
            ?: "Passed. Four contacts, two double taps, one finger at a time. Cancellation counted separately.")
        finish(if (outcome.isSuccess) Activity.RESULT_OK else Activity.RESULT_CANCELED, result)
    }

    private fun testPad() {
        runOnMainSync {
            val root = FrameLayout(targetContext)
            pad = PracticePad(targetContext)
            root.addView(pad)
            pad.layout(0, 0, 600, 450)
        }
        val playback = Playback(TapPlan(2, Setup(Pattern.DOUBLE, 100)), 0)
        repeat(4) {
            val wait = checkNotNull(playback.delay(SystemClock.uptimeMillis()))
            if (wait > 0) SystemClock.sleep(wait)
            val x = 100f + 400f * playback.plan.indices.single()
            val down = SystemClock.uptimeMillis()
            playback.sent(down)
            event(down, MotionEvent.ACTION_DOWN, x)
            SystemClock.sleep(playback.plan.setup.durationMs)
            event(down, MotionEvent.ACTION_UP, x)
            playback.finished(true, SystemClock.uptimeMillis())
        }
        check(pad.contacts == 4 && pad.doubles == 2 && pad.peak == 1 && pad.cancelled == 0) {
            "Unexpected pad counts: ${pad.contacts} contacts, ${pad.doubles} pairs, peak ${pad.peak}, ${pad.cancelled} cancelled"
        }
        runOnMainSync(pad::reset)
        val down = SystemClock.uptimeMillis()
        event(down, MotionEvent.ACTION_DOWN, 100f)
        event(down, MotionEvent.ACTION_CANCEL, 100f)
        check(pad.cancelled == 1 && pad.doubles == 0)
    }

    private fun event(down: Long, action: Int, x: Float) = runOnMainSync {
        val input = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, 200f, 0)
        try {
            pad.dispatchTouchEvent(input)
        } finally {
            input.recycle()
        }
    }
}
