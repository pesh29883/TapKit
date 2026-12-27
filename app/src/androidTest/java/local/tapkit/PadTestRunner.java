package local.tapkit;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.widget.FrameLayout;

/** Exercises the real device gesture detector using a detached pad, without system input. */
public final class PadTestRunner extends Instrumentation {
    private PracticePad pad;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            runOnMainSync(() -> {
                FrameLayout root = new FrameLayout(getTargetContext());
                pad = new PracticePad(getTargetContext());
                root.addView(pad);
                pad.layout(0, 0, 600, 450);
            });
            Playback run = new Playback(new TapPlan(2, 100, false, true), 0);
            for (int i = 0; i < 4; i++) {
                long wait = run.delay(SystemClock.uptimeMillis());
                if (wait > 0) SystemClock.sleep(wait);
                int x = 100 + 400 * run.plan.first();
                long down = SystemClock.uptimeMillis();
                run.sent(down);
                event(down, MotionEvent.ACTION_DOWN, x);
                SystemClock.sleep(run.plan.duration());
                event(down, MotionEvent.ACTION_UP, x);
                run.finished(true, SystemClock.uptimeMillis());
            }
            check("touches", 4);
            check("doubles", 2);
            check("peak", 1);
            check("cancelled", 0);
            runOnMainSync(pad::reset);
            long down = SystemClock.uptimeMillis();
            event(down, MotionEvent.ACTION_DOWN, 100);
            event(down, MotionEvent.ACTION_CANCEL, 100);
            check("cancelled", 1);
            check("doubles", 0);
            result.putString("status", "Passed. Four contacts, two double taps, one finger at a time. Cancellation counted separately.");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("status", failure.toString());
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private void event(long down, int action, int x) {
        runOnMainSync(() -> {
            MotionEvent input = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, 200, 0);
            try { pad.dispatchTouchEvent(input); }
            finally { input.recycle(); }
        });
    }

    private void check(String name, int expected) throws ReflectiveOperationException {
        java.lang.reflect.Field count = PracticePad.class.getDeclaredField(name);
        count.setAccessible(true);
        int actual = count.getInt(pad);
        if (actual != expected) throw new AssertionError(name + " expected " + expected + ", saw " + actual);
    }
}
