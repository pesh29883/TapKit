package local.tapkit

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Path
import android.graphics.Point
import android.graphics.Region
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityEvent.TYPE_TOUCH_INTERACTION_END
import android.view.accessibility.AccessibilityEvent.TYPE_TOUCH_INTERACTION_START
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import java.lang.ref.WeakReference

class TapService : AccessibilityService() {
    companion object {
        private var instance = WeakReference<TapService>(null)
        val connected get() = instance.get()
        internal var onChange: (() -> Unit)? = null
    }

    private val handler = Handler(Looper.getMainLooper())
    private val settings by lazy { SettingsStore(this) }
    private val accessibility by lazy { getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager }
    private val power by lazy { getSystemService(POWER_SERVICE) as PowerManager }
    private val keyguard by lazy { getSystemService(KEYGUARD_SERVICE) as KeyguardManager }
    private var controls: Controls? = null
    private var run: Playback? = null
    private var targets = emptyList<Point>()
    private var guard = false
    private var registered = false
    private var orientation = 0
    val visible get() = controls != null
    val playing get() = run != null
    val setup get() = settings.read()
    private val locked get() = !power.isInteractive || keyguard.isKeyguardLocked

    private val tick = Runnable { sendStep() }
    private val timeout = Runnable { finishWithMessage("Android did not finish the tap.") }
    private val hold = Runnable {
        run?.takeIf { it.waitingForRelease }?.let { controls?.progress(it.completed, true) }
    }
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = hide()
    }

    override fun onServiceConnected() {
        instance = WeakReference(this)
        orientation = resources.configuration.orientation
        if (!registered) {
            registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
            registered = true
        }
        onChange?.invoke()
    }

    fun show() {
        if (visible || locked) return
        try {
            controls = Controls(this)
            controls?.open()
        } catch (error: RuntimeException) {
            if (error !is WindowManager.BadTokenException && error !is SecurityException) throw error
            hide()
            message("Could not show controls. Re-enable TapKit in Accessibility.")
        }
        onChange?.invoke()
    }

    fun hide() {
        stop()
        controls?.close()
        controls = null
        onChange?.invoke()
    }

    fun updatePattern(pattern: Pattern) {
        if (!playing) controls?.setPattern(pattern)
    }

    fun useAllTargets() {
        settings.save(setup.copy(pattern = Pattern.TOGETHER))
        updatePattern(Pattern.TOGETHER)
        onChange?.invoke()
        message("Together mode • saved targets enabled")
    }

    fun start() {
        val overlay = controls ?: return
        if (playing || locked) return
        targets = overlay.positions() ?: return message("Move the controls away from your targets first.")
        val plan = TapPlan(targets.size, setup)
        if (plan.setup.autoPause && accessibility.isTouchExplorationEnabled) {
            return message("Touch exploration is already active. Turn off Auto-pause in TapKit to continue.")
        }
        guard = plan.setup.autoPause
        overlay.playing(true)
        val active = Playback(plan, SystemClock.uptimeMillis() + if (guard) 450 else 150)
        run = active
        onChange?.invoke()
        if (guard) {
            if (!configureGuard(true)) return finishWithMessage("Auto-pause unavailable. Try switching it off in TapKit.")
            // Android recreates the touch input filter asynchronously after the flag changes.
            passThrough()
            if (run !== active) return
            handler.postDelayed(::passThrough, 120)
            handler.postDelayed(::passThrough, 320)
        }
        active.deadline?.let { end ->
            handler.postAtTime({ if (run === active) finishWithMessage("Timer finished") }, end)
        }
        schedule()
    }

    private fun configureGuard(enabled: Boolean): Boolean {
        val info = serviceInfo ?: return false
        info.eventTypes = if (enabled) TYPE_TOUCH_INTERACTION_START or TYPE_TOUCH_INTERACTION_END else 0
        info.flags = if (enabled) info.flags or FLAG_REQUEST_TOUCH_EXPLORATION_MODE
            else info.flags and FLAG_REQUEST_TOUCH_EXPLORATION_MODE.inv()
        return try {
            serviceInfo = info
            true
        } catch (_: SecurityException) { false }
    }

    private fun passThrough() {
        if (!guard || !playing) return
        try {
            val screen = (getSystemService(WINDOW_SERVICE) as WindowManager).maximumWindowMetrics.bounds
            val side = maxOf(screen.width(), screen.height()) + 1
            setTouchExplorationPassthroughRegion(Display.DEFAULT_DISPLAY, Region(0, 0, side, side))
        } catch (_: RuntimeException) {
            finishWithMessage("Touch pass-through unavailable. Tapping stopped.")
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val active = run ?: return
        if (!guard) return
        when (event.eventType) {
            TYPE_TOUCH_INTERACTION_START -> active.touchStart()
            TYPE_TOUCH_INTERACTION_END -> active.touchEnd(SystemClock.uptimeMillis())
            else -> return
        }
        schedule()
    }

    private fun schedule() {
        handler.removeCallbacks(tick)
        handler.removeCallbacks(hold)
        val active = run ?: return
        controls?.progress(active.completed, false)
        if (active.waitingForRelease) handler.postDelayed(hold, 200)
        active.delay(SystemClock.uptimeMillis())?.let { handler.postDelayed(tick, it) }
    }

    private fun sendStep() {
        val active = run ?: return
        val now = SystemClock.uptimeMillis()
        if (active.delay(now) != 0L) return
        if (locked || controls?.ready != true) return hide()
        if (guard && !accessibility.isTouchExplorationEnabled) {
            return finishWithMessage("Android did not enable Auto-pause. Switch it off in TapKit to continue.")
        }
        val gesture = GestureDescription.Builder()
        for (i in active.plan.indices) {
            val point = targets[i]
            val path = Path().apply { moveTo(point.x.toFloat(), point.y.toFloat()) }
            gesture.addStroke(GestureDescription.StrokeDescription(path, 0, active.plan.setup.durationMs))
        }
        active.sent(now)
        handler.postDelayed(timeout, 3000)
        val callback = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription) = finish(true)
            override fun onCancelled(gestureDescription: GestureDescription) = finish(false)
            private fun finish(ok: Boolean) {
                // A stopped session must never enqueue taps in a later session.
                if (run !== active) return
                handler.removeCallbacks(timeout)
                if (active.finished(ok, SystemClock.uptimeMillis())) schedule()
                else finishWithMessage("Android interrupted three taps. Try a slower interval.")
            }
        }
        try {
            if (!dispatchGesture(gesture.build(), callback, handler)) finishWithMessage("Android refused the tap.")
        } catch (error: RuntimeException) {
            if (error !is SecurityException && error !is IllegalStateException) throw error
            finishWithMessage("Could not send taps. Check TapKit in Accessibility.")
        }
    }

    fun stop() {
        run = null
        targets = emptyList()
        handler.removeCallbacksAndMessages(null)
        if (guard) {
            guard = false
            if (!configureGuard(false) && connected === this) message("Disable TapKit in Accessibility to reset touch mode.")
        }
        controls?.playing(false)
        onChange?.invoke()
    }

    private fun finishWithMessage(text: String) {
        stop()
        message(text)
    }

    private fun message(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (orientation == newConfig.orientation) return
        orientation = newConfig.orientation
        if (visible) {
            hide()
            show()
        }
    }

    override fun onInterrupt() = stop()

    private fun disconnect() {
        if (connected === this) instance.clear()
        hide()
        if (registered) unregisterReceiver(screenOff)
        registered = false
    }

    override fun onUnbind(intent: Intent): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }
}
