package local.tapkit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import static local.tapkit.Ui.*;

final class PracticePad extends View {
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] x = new float[10], y = new float[10];
    private final float unit;
    private int touches, peak, fingers, doubles, cancelled;
    private GestureDetector detector;
    private long last;
    private boolean held;

    PracticePad(Context c) {
        super(c);
        unit = getResources().getDisplayMetrics().density;
        setBackground(box(c, INK, 22));
        brush.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        setContentDescription("Practice pad. Place targets here to count touches.");
        reset();
    }

    void reset() {
        touches = peak = fingers = doubles = cancelled = 0;
        detector = new GestureDetector(getContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onDoubleTapEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_UP && peakThisGesture == 1) doubles++;
                return true;
            }
        });
        held = false;
        invalidate();
    }

    private int peakThisGesture;

    @android.annotation.SuppressLint("ClickableViewAccessibility") // Measures raw pointer contacts, no click action.
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            peakThisGesture = 0;
        }
        peakThisGesture = Math.max(peakThisGesture, e.getPointerCount());
        if (action == MotionEvent.ACTION_CANCEL) cancelled++;
        detector.onTouchEvent(e);
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            touches++;
            peak = Math.max(peak, e.getPointerCount());
        }
        fingers = Math.min(10, e.getPointerCount());
        for (int i = 0; i < fingers; i++) { x[i] = e.getX(i); y[i] = e.getY(i); }
        held = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL;
        last = SystemClock.uptimeMillis();
        invalidate();
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth() / unit, h = getHeight() / unit;
        c.scale(unit, unit);
        brush.setStyle(Paint.Style.FILL);
        brush.setColor(0xff375953);
        for (int i = 18; i < w - 12; i += 18)
            for (int j = 46; j < h - 38; j += 18) c.drawCircle(i, j, 1.1f, brush);
        brush.setTextSize(14);
        brush.setColor(MINT);
        c.drawText("Practice pad", 18, 26, brush);
        brush.setTextAlign(Paint.Align.RIGHT);
        brush.setColor(WHITE);
        c.drawText(touches + " contacts", w - 18, 26, brush);
        brush.setTextAlign(Paint.Align.CENTER);
        brush.setTextSize(13);
        if (peak == 0) c.drawText("Place targets here to test", w/2, h - 17, brush);
        else {
            c.drawText("Double taps   " + doubles + "     •     Most at once   " + peak, w/2, h - 17, brush);
            if (cancelled > 0) c.drawText("Cancelled   " + cancelled, w/2, h - 37, brush);
        }
        brush.setTextAlign(Paint.Align.LEFT);
        float fade = held ? 1 : 1 - (SystemClock.uptimeMillis() - last) / 320f;
        if (fade <= 0 || fingers == 0) return;
        brush.setColor(MINT);
        brush.setAlpha((int)(fade * 255));
        for (int i = 0; i < fingers; i++) {
            brush.setStyle(Paint.Style.FILL);
            c.drawCircle(x[i] / unit, y[i] / unit, 6, brush);
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeWidth(2);
            c.drawCircle(x[i] / unit, y[i] / unit, 15 + (1 - fade) * 15, brush);
        }
        if (!held) postInvalidateOnAnimation();
    }
}
