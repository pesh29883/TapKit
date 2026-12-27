package local.tapkit;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.widget.Toast;

import static android.view.accessibility.AccessibilityEvent.*;
import static android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE;

public final class TapService extends AccessibilityService {
    static TapService connected;
    static Runnable changed;
    private Controls controls;
    private Playback run;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::sendStep;
    private final Runnable showHold = () -> {
        if (playing() && run.waitingForRelease()) controls.progress(run.completed(), true);
    };
    private final Runnable timeout = () -> fail("Android did not finish the tap.");
    private Point[] targets;
    private boolean guard;
    private boolean registered;
    private int orientation;
    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { hide(); }
    };

    @Override protected void onServiceConnected() {
        connected = this;
        orientation = getResources().getConfiguration().orientation;
        if (!registered) {
            registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
            registered = true;
        }
        notifyUi();
    }

    private void notifyUi() { if (changed != null) changed.run(); }
    boolean visible() { return controls != null; }
    boolean playing() { return run != null; }

    void show() {
        if (visible()) return;
        controls = new Controls(this);
        try {
            controls.open();
        } catch (WindowManager.BadTokenException | SecurityException e) {
            hide();
            message("Could not show controls. Re-enable TapKit in Accessibility.");
        }
        notifyUi();
    }

    void hide() {
        stop();
        if (controls != null) controls.close();
        controls = null;
        notifyUi();
    }

    void start() {
        if (playing() || !visible() || locked()) return;
        targets = controls.positions();
        if (targets == null) {
            message("Move the controls away from your targets first.");
            return;
        }
        SharedPreferences p = getSharedPreferences("setup", MODE_PRIVATE);
        TapPlan plan = new TapPlan(targets.length, p.getInt("interval", 250),
                p.getBoolean("together", true), p.getBoolean("pairs", false));
        guard = p.getBoolean("pause", true);
        if (guard && getSystemService(AccessibilityManager.class).isTouchExplorationEnabled()) {
            guard = false;
            message("Touch exploration is already active. Turn off Auto-pause in TapKit to continue.");
            return;
        }
        controls.playing(true);
        run = new Playback(plan, SystemClock.uptimeMillis() + (guard ? 450 : 150));
        notifyUi();
        if (guard) {
            try {
                configureGuard(true);
                passThrough();
                if (run == null) return;
                // Android applies service changes asynchronously and can recreate its input filter.
                handler.postDelayed(this::passThrough, 120);
                handler.postDelayed(this::passThrough, 320);
            } catch (RuntimeException e) {
                fail("Auto-pause unavailable. Try switching it off in TapKit.");
                return;
            }
        }
        schedule();
    }

    private void configureGuard(boolean enabled) {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) throw new IllegalStateException("Service disconnected");
        info.eventTypes = enabled ? TYPE_TOUCH_INTERACTION_START | TYPE_TOUCH_INTERACTION_END : 0;
        if (enabled) info.flags |= FLAG_REQUEST_TOUCH_EXPLORATION_MODE;
        else info.flags &= ~FLAG_REQUEST_TOUCH_EXPLORATION_MODE;
        setServiceInfo(info);
    }

    private void passThrough() {
        if (!guard || run == null) return;
        try {
            Rect screen = getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
            setTouchExplorationPassthroughRegion(Display.DEFAULT_DISPLAY,
                    new Region(0, 0, Math.max(screen.width(), screen.height()) + 1,
                            Math.max(screen.width(), screen.height()) + 1));
        } catch (RuntimeException e) {
            fail("Touch pass-through unavailable. Auto tapping stopped.");
        }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!guard || run == null) return;
        if (event.getEventType() == TYPE_TOUCH_INTERACTION_START) run.touchStart();
        else if (event.getEventType() == TYPE_TOUCH_INTERACTION_END) run.touchEnd(SystemClock.uptimeMillis());
        else return;
        schedule();
    }

    private void schedule() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(showHold);
        if (run == null) return;
        controls.progress(run.completed(), false);
        if (run.waitingForRelease()) handler.postDelayed(showHold, 200);
        long delay = run.delay(SystemClock.uptimeMillis());
        if (delay >= 0) handler.postDelayed(tick, delay);
    }

    private boolean locked() {
        return !getSystemService(PowerManager.class).isInteractive()
                || getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    private void sendStep() {
        Playback active = run;
        if (active == null || active.delay(SystemClock.uptimeMillis()) != 0) return;
        if (locked() || !controls.ready()) { hide(); return; }
        if (guard && !getSystemService(AccessibilityManager.class).isTouchExplorationEnabled()) {
            fail("Android did not enable Auto-pause. Switch it off in TapKit to tap manually.");
            return;
        }
        GestureDescription.Builder builder = new GestureDescription.Builder();
        for (int i = active.plan.first(); i < active.plan.end(); i++) {
            Point target = targets[i];
            Path path = new Path();
            path.moveTo(target.x, target.y);
            builder.addStroke(new GestureDescription.StrokeDescription(path, 0, active.plan.duration()));
        }
        active.sent(SystemClock.uptimeMillis());
        handler.postDelayed(timeout, 3000);
        GestureResultCallback callback = new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription gesture) { finish(true); }
            @Override public void onCancelled(GestureDescription gesture) { finish(false); }

            private void finish(boolean ok) {
                if (run != active) return;
                handler.removeCallbacks(timeout);
                if (!active.finished(ok, SystemClock.uptimeMillis())) {
                    fail("Android interrupted three taps. Try a slower interval.");
                } else schedule();
            }
        };
        try {
            if (!dispatchGesture(builder.build(), callback, handler)) fail("Android refused the tap.");
        } catch (IllegalStateException | SecurityException e) {
            fail("Could not send taps. Check TapKit in Accessibility.");
        }
    }

    void stop() {
        run = null;
        handler.removeCallbacksAndMessages(null);
        if (guard) {
            guard = false;
            if (getServiceInfo() != null) configureGuard(false);
        }
        if (controls != null) controls.playing(false);
        notifyUi();
    }

    private void fail(String reason) { stop(); message(reason); }
    void message(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (orientation == config.orientation) return;
        orientation = config.orientation;
        if (visible()) { hide(); show(); }
    }

    @Override public void onInterrupt() { stop(); }

    private void disconnect() {
        if (connected == this) connected = null;
        hide();
        if (registered) unregisterReceiver(screenOff);
        registered = false;
    }

    @Override public boolean onUnbind(Intent intent) {
        disconnect();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() { disconnect(); super.onDestroy(); }
}
