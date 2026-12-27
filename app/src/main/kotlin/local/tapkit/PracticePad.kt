package local.tapkit

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View

class PracticePad(context: Context) : View(context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val unit = resources.displayMetrics.density
    private val x = FloatArray(TapPlan.MAX_POINTS)
    private val y = FloatArray(TapPlan.MAX_POINTS)
    private var fingers = 0
    private var currentPeak = 0
    private var last = 0L
    private var held = false
    var contacts = 0
        private set
    var peak = 0
        private set
    var doubles = 0
        private set
    var cancelled = 0
        private set
    private var detector = newDetector()

    init {
        background = context.box(ink, 22)
        contentDescription = "Practice pad. Place targets here to count touches."
    }

    private fun newDetector() = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onDoubleTapEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_UP && currentPeak == 1) doubles++
            return true
        }
    })

    fun reset() {
        contacts = 0
        peak = 0
        fingers = 0
        doubles = 0
        cancelled = 0
        held = false
        detector = newDetector()
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility") // Measures pointer events without a click action.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            parent?.requestDisallowInterceptTouchEvent(true)
            currentPeak = 0
        }
        currentPeak = maxOf(currentPeak, event.pointerCount)
        if (action == MotionEvent.ACTION_CANCEL) cancelled++
        detector.onTouchEvent(event)
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            contacts++
            peak = maxOf(peak, event.pointerCount)
        }
        fingers = minOf(x.size, event.pointerCount)
        for (i in 0 until fingers) {
            x[i] = event.getX(i)
            y[i] = event.getY(i)
        }
        held = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL
        last = SystemClock.uptimeMillis()
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val w = width / unit
        val h = height / unit
        canvas.scale(unit, unit)
        brush.style = Paint.Style.FILL
        brush.color = 0xff375953.toInt()
        for (i in 18 until w.toInt() - 12 step 18) {
            for (j in 46 until h.toInt() - 38 step 18) canvas.drawCircle(i.toFloat(), j.toFloat(), 1.1f, brush)
        }
        brush.textSize = 14f
        brush.color = mint
        canvas.drawText("Practice pad", 18f, 26f, brush)
        brush.textAlign = Paint.Align.RIGHT
        brush.color = Color.WHITE
        canvas.drawText("$contacts contacts", w - 18, 26f, brush)
        brush.textAlign = Paint.Align.CENTER
        brush.textSize = 13f
        val info = if (peak == 0) "Place targets here to test" else "Double taps   $doubles     •     Most at once   $peak"
        canvas.drawText(info, w / 2, h - 17, brush)
        if (cancelled > 0) canvas.drawText("Cancelled   $cancelled", w / 2, h - 37, brush)
        brush.textAlign = Paint.Align.LEFT
        val fade = if (held) 1f else 1f - (SystemClock.uptimeMillis() - last) / 320f
        if (fade <= 0 || fingers == 0) return
        brush.color = mint
        brush.alpha = (fade * 255).toInt()
        for (i in 0 until fingers) {
            brush.style = Paint.Style.FILL
            canvas.drawCircle(x[i] / unit, y[i] / unit, 6f, brush)
            brush.style = Paint.Style.STROKE
            brush.strokeWidth = 2f
            canvas.drawCircle(x[i] / unit, y[i] / unit, 15 + (1 - fade) * 15, brush)
        }
        if (!held) postInvalidateOnAnimation()
    }
}
