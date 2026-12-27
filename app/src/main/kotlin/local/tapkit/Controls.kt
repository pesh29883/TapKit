package local.tapkit

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.view.*
import android.view.WindowManager.LayoutParams
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/** Each target is a separate small window. Only the stop control remains during playback. */
@SuppressLint("ClickableViewAccessibility") // The stop control clicks on down. Grip and rings only drag.
internal class Controls(private val service: TapService) {
    private val wm = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val metrics = wm.currentWindowMetrics
    private val data = service.getSharedPreferences(
        if (metrics.bounds.height() > metrics.bounds.width()) "portrait" else "landscape", 0
    )
    private val bounds = Rect(metrics.bounds).apply {
        val safe = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
        set(left + safe.left, top + safe.top, right - safe.right, bottom - safe.bottom)
    }
    private val size = minOf(service.dp(48), (bounds.width() - 8) / 5).coerceAtLeast(1)
    private val fullWidth = size * 5
    private val markers = mutableListOf<TextView>()
    private var single = service.setup.pattern == Pattern.SINGLE
    private val bar = LinearLayout(service).apply {
        background = service.box(ink, 24)
        gravity = Gravity.CENTER_VERTICAL
        elevation = service.dp(6).toFloat()
        layoutDirection = View.LAYOUT_DIRECTION_LTR
    }
    private val play = key("▶", "Start tapping") { service.start() }.apply {
        setTextColor(ink)
        background = service.box(mint, 24)
    }
    private val stop = key("■", "Stop tapping") { service.stop() }.apply {
        layoutParams.width = size * 2
        textSize = 15f
        isSingleLine = true
        background = service.box(red, 24)
        visibility = View.GONE
        setOnTouchListener { v, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) v.performClick()
            true
        }
    }
    private val plus = key("+", "Add target") {
        if (single) {
            service.useAllTargets()
            if (markers.size > 1) return@key
        }
        if (markers.size < TapPlan.MAX_POINTS) {
            addPoint(freePlace())
            save()
        }
    }
    private val minus = key("−", "Remove last target") {
        if (!single && markers.size > 1) {
            wm.removeView(markers.removeAt(markers.lastIndex))
            updateKeys()
            save()
        }
    }
    private val grip = key("⠿", "Drag controls").apply { setOnTouchListener(Drag(bar)) }
    private val closeButton = key("×", "Close controls") { service.hide() }

    private fun key(symbol: String, description: String, click: (() -> Unit)? = null): TextView =
        service.label(symbol, 23, Color.WHITE, true).apply {
            contentDescription = description
            gravity = Gravity.CENTER
            if (click != null) setOnClickListener { click() }
            bar.addView(this, size, size)
        }

    fun open() {
        val initial = Point(bounds.centerX() - fullWidth / 2, bounds.top + service.dp(12))
        wm.addView(bar, layout(fullWidth, load("bar", initial)))
        repeat(data.getInt("count", 1).coerceIn(1, TapPlan.MAX_POINTS)) {
            addPoint(load("p$it", freePlace()))
        }
    }

    private fun load(name: String, fallback: Point) =
        Point(data.getInt(name + "x", fallback.x), data.getInt(name + "y", fallback.y))

    private val View.params get() = layoutParams as LayoutParams

    private fun save() {
        val edit = data.edit().putInt("count", markers.size)
        fun write(name: String, view: View) {
            edit.putInt(name + "x", view.params.x).putInt(name + "y", view.params.y)
        }
        write("bar", bar)
        markers.forEachIndexed { i, v -> write("p$i", v) }
        edit.apply()
    }

    @SuppressLint("RtlHardcoded") // Absolute screen coordinates originate at the physical left.
    private fun layout(width: Int, point: Point) = LayoutParams(
        width, size, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT
    ).apply {
        setFitInsetsTypes(0)
        gravity = Gravity.TOP or Gravity.LEFT
        move(this, point.x, point.y)
    }

    private fun move(params: LayoutParams, x: Int, y: Int) {
        params.x = maxOf(bounds.left, minOf(bounds.right - params.width, x))
        params.y = maxOf(bounds.top, minOf(bounds.bottom - size, y))
    }

    private fun area(view: View) = with(view.params) { Rect(x, y, x + width, y + size) }

    private fun freePlace(): Point {
        val cx = bounds.centerX() - size / 2
        val cy = bounds.centerY() - size / 2
        val step = size + service.dp(6)
        fun offset(index: Int) = ((index + 1) / 2) * (if (index % 2 == 1) step else -step)
        for (i in 0..120) {
            val x = cx + offset(i % 11)
            val y = cy + offset(i / 11)
            val candidate = Rect(x, y, x + size, y + size)
            if (!bounds.contains(candidate) || Rect.intersects(candidate, area(bar))) continue
            if (markers.none { Rect.intersects(candidate, area(it)) }) return Point(x, y)
        }
        return Point(cx, cy)
    }

    private fun addPoint(point: Point) {
        val number = markers.size + 1
        val marker = service.label(number.toString(), 14, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            contentDescription = "Drag target $number"
            setShadowLayer(4f, 0f, 1f, Color.BLACK)
            background = service.box(0x99153935.toInt(), 32).apply { setStroke(service.dp(3), mint) }
            setOnTouchListener(Drag(this))
            if (single && number > 1) visibility = View.GONE
        }
        wm.addView(marker, layout(size, point))
        markers.add(marker)
        updateKeys()
    }

    private fun updateKeys() {
        plus.isEnabled = single || markers.size < TapPlan.MAX_POINTS
        minus.isEnabled = !single && markers.size > 1
        for (v in listOf(plus, minus)) v.alpha = if (v.isEnabled) 1f else .35f
    }

    fun setPattern(pattern: Pattern) {
        single = pattern == Pattern.SINGLE
        updateKeys()
        playing(false)
    }

    fun positions(): List<Point>? {
        val xy = IntArray(2)
        bar.getLocationOnScreen(xy)
        val menu = Rect(xy[0], xy[1], xy[0] + fullWidth, xy[1] + size)
        val active = if (single) markers.take(1) else markers
        return active.map { marker ->
            if (!marker.isLaidOut || !marker.isShown) return null
            marker.getLocationOnScreen(xy)
            val point = Point(xy[0] + size / 2, xy[1] + size / 2)
            if (menu.contains(point.x, point.y)) return null
            point
        }
    }

    val ready get() = stop.isShown && bar.isAttachedToWindow

    fun progress(gestures: Int, paused: Boolean) {
        val text = if (paused) service.getString(R.string.held) else service.getString(R.string.gestures, gestures)
        if (text != stop.text) stop.text = text
    }

    fun playing(running: Boolean) {
        if (bar.parent == null) return
        markers.forEachIndexed { i, v ->
            v.visibility = if (running || (single && i > 0)) View.GONE else View.VISIBLE
        }
        for (v in listOf(play, plus, minus, grip, closeButton)) {
            v.visibility = if (running) View.GONE else View.VISIBLE
        }
        stop.visibility = if (running) View.VISIBLE else View.GONE
        val params = bar.params
        params.width = if (running) size * 2 else fullWidth
        wm.updateViewLayout(bar, params)
    }

    fun close() {
        for (v in markers + bar) if (v.parent != null) wm.removeView(v)
        markers.clear()
    }

    private inner class Drag(private val window: View) : View.OnTouchListener {
        private var dx = 0f
        private var dy = 0f

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            val params = window.params
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dx = params.x - e.rawX
                    dy = params.y - e.rawY
                }
                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                    move(params, (e.rawX + dx).roundToInt(), (e.rawY + dy).roundToInt())
                    wm.updateViewLayout(window, params)
                    if (e.actionMasked == MotionEvent.ACTION_UP) save()
                }
                MotionEvent.ACTION_CANCEL -> save()
            }
            return true
        }
    }
}
