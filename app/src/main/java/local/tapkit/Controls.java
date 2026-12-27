package local.tapkit;

import android.annotation.SuppressLint;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import static local.tapkit.Ui.*;
import static android.view.WindowManager.LayoutParams.*;

/** Small accessibility windows. Target windows disappear completely during playback. */
final class Controls {
    private final TapService service;
    private final WindowManager wm;
    private final SharedPreferences data;
    private final Rect bounds;
    private final int size;
    private final LinearLayout bar;
    private final TextView play, stop, add, remove, grip, close;
    private final ArrayList<View> markers = new ArrayList<>();
    private final int fullWidth;

    @SuppressLint("ClickableViewAccessibility") // Stop calls performClick on down. Grip is drag-only.
    Controls(TapService service) {
        this.service = service;
        wm = service.getSystemService(WindowManager.class);
        WindowMetrics metrics = wm.getCurrentWindowMetrics();
        bounds = new Rect(metrics.getBounds());
        data = service.getSharedPreferences(bounds.height() > bounds.width() ? "portrait" : "landscape", 0);
        Insets safe = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        bounds.set(bounds.left + safe.left, bounds.top + safe.top,
                bounds.right - safe.right, bounds.bottom - safe.bottom);
        size = Math.min(dp(service, 48), (bounds.width() - 8) / 5);
        fullWidth = size * 5;
        bar = new LinearLayout(service);
        bar.setBackground(box(service, INK, 24));
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setElevation(dp(service, 6));
        play = key("▶", "Start tapping", v -> service.start());
        play.setTextColor(INK);
        play.setBackground(box(service, MINT, 24));
        stop = key("■", "Stop tapping", v -> service.stop());
        stop.getLayoutParams().width = size * 2;
        stop.setTextSize(15);
        stop.setSingleLine(true);
        stop.setBackground(box(service, RED, 24));
        stop.setVisibility(View.GONE);
        stop.setOnTouchListener((v,e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) v.performClick();
            return true;
        });
        add = key("+", "Add target", v -> {
            if (markers.size() < TapPlan.MAX_POINTS) {
                addPoint(freePlace());
                save();
            }
        });
        remove = key("−", "Remove last target", v -> {
            if (markers.size() > 1) {
                wm.removeView(markers.remove(markers.size() - 1));
                updateKeys();
                save();
            }
        });
        grip = key("⠿", "Drag controls", null);
        grip.setOnTouchListener(new Drag(bar));
        close = key("×", "Close controls", v -> service.hide());
    }

    private TextView key(String symbol, String description, View.OnClickListener click) {
        TextView key = label(service, symbol, 23, WHITE, true);
        key.setContentDescription(description);
        key.setGravity(Gravity.CENTER);
        if (click != null) key.setOnClickListener(click);
        bar.addView(key, size, size);
        return key;
    }

    void open() {
        Point initial = new Point(bounds.centerX() - fullWidth / 2, bounds.top + dp(service, 12));
        Point anchor = load("bar", initial);
        wm.addView(bar, layout(fullWidth, anchor));
        int count = data.getInt("count", 1);
        for (int i = 0; i < count; i++) addPoint(load("p" + i, freePlace()));
    }

    private Point load(String name, Point fallback) {
        return new Point(data.getInt(name + "x", fallback.x), data.getInt(name + "y", fallback.y));
    }

    private void save() {
        SharedPreferences.Editor edit = data.edit().putInt("count", markers.size());
        for (int i = -1; i < markers.size(); i++) {
            String name = i < 0 ? "bar" : "p" + i;
            WindowManager.LayoutParams p = params(i < 0 ? bar : markers.get(i));
            edit.putInt(name + "x", p.x).putInt(name + "y", p.y);
        }
        edit.apply();
    }

    @SuppressLint("RtlHardcoded") // Gesture coordinates are absolute from the physical left.
    private WindowManager.LayoutParams layout(int width, Point anchor) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(width, size,
                TYPE_ACCESSIBILITY_OVERLAY, FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.setFitInsetsTypes(0);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        move(p, anchor.x, anchor.y);
        return p;
    }

    private static WindowManager.LayoutParams params(View view) {
        return (WindowManager.LayoutParams) view.getLayoutParams();
    }

    private void move(WindowManager.LayoutParams p, int x, int y) {
        p.x = Math.max(bounds.left, Math.min(bounds.right - p.width, x));
        p.y = Math.max(bounds.top, Math.min(bounds.bottom - size, y));
    }

    private Rect area(View view) {
        WindowManager.LayoutParams p = params(view);
        return new Rect(p.x, p.y, p.x + p.width, p.y + size);
    }

    private Point freePlace() {
        int cx = bounds.centerX() - size / 2, cy = bounds.centerY() - size / 2;
        int step = size + dp(service, 6);
        for (int i = 0; i < 121; i++) {
            int col = i % 11, row = i / 11;
            int x = cx + ((col + 1) / 2) * (col % 2 == 1 ? step : -step);
            int y = cy + ((row + 1) / 2) * (row % 2 == 1 ? step : -step);
            Rect candidate = new Rect(x, y, x + size, y + size);
            if (!bounds.contains(candidate) || Rect.intersects(candidate, area(bar))) continue;
            boolean free = true;
            for (View marker : markers) if (Rect.intersects(candidate, area(marker))) free = false;
            if (free) return new Point(x, y);
        }
        return new Point(cx, cy);
    }

    @SuppressLint("ClickableViewAccessibility") // A target can only be repositioned.
    private void addPoint(Point point) {
        int number = markers.size() + 1;
        TextView marker = label(service, String.valueOf(number), 14, WHITE, true);
        marker.setGravity(Gravity.CENTER);
        marker.setContentDescription("Drag target " + number);
        marker.setShadowLayer(4, 0, 1, Color.BLACK);
        GradientDrawable ring = box(service, 0x99153935, 32);
        ring.setStroke(dp(service, 3), MINT);
        marker.setBackground(ring);
        marker.setOnTouchListener(new Drag(marker));
        wm.addView(marker, layout(size, point));
        markers.add(marker);
        updateKeys();
    }

    private void updateKeys() {
        add.setEnabled(markers.size() < TapPlan.MAX_POINTS);
        remove.setEnabled(markers.size() > 1);
        add.setAlpha(add.isEnabled() ? 1 : .35f);
        remove.setAlpha(remove.isEnabled() ? 1 : .35f);
    }

    // Use measured screen coordinates so status bar offsets never shift a tap.
    Point[] positions() {
        int[] xy = new int[2];
        bar.getLocationOnScreen(xy);
        Rect menu = new Rect(xy[0], xy[1], xy[0] + fullWidth, xy[1] + size);
        Point[] points = new Point[markers.size()];
        for (int i = 0; i < markers.size(); i++) {
            View marker = markers.get(i);
            if (!marker.isLaidOut()) return null;
            marker.getLocationOnScreen(xy);
            Point point = new Point(xy[0] + size / 2, xy[1] + size / 2);
            if (menu.contains(point.x, point.y)) return null;
            points[i] = point;
        }
        return points;
    }

    boolean ready() { return stop.isShown() && bar.isAttachedToWindow(); }

    void progress(int gestures, boolean paused) {
        String text = paused ? service.getString(R.string.held)
                : service.getString(R.string.gestures, gestures);
        if (!text.contentEquals(stop.getText())) stop.setText(text);
    }

    void playing(boolean running) {
        if (!bar.isAttachedToWindow()) return;
        for (View v : markers) v.setVisibility(running ? View.GONE : View.VISIBLE);
        for (View v : new View[]{play, add, remove, grip, close})
            v.setVisibility(running ? View.GONE : View.VISIBLE);
        stop.setVisibility(running ? View.VISIBLE : View.GONE);
        WindowManager.LayoutParams p = params(bar);
        p.width = running ? size * 2 : fullWidth;
        wm.updateViewLayout(bar, p);
    }

    void close() {
        for (View v : markers) if (v.isAttachedToWindow() || v.getParent() != null) wm.removeView(v);
        if (bar.getParent() != null) wm.removeView(bar);
        markers.clear();
    }

    private final class Drag implements View.OnTouchListener {
        final View window;
        float dx, dy;
        Drag(View window) { this.window = window; }

        @SuppressLint("ClickableViewAccessibility") // Drag only, no click action.
        @Override public boolean onTouch(View v, MotionEvent e) {
            WindowManager.LayoutParams p = params(window);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN -> {
                    dx = p.x - e.getRawX();
                    dy = p.y - e.getRawY();
                }
                case MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                    move(p, Math.round(e.getRawX() + dx), Math.round(e.getRawY() + dy));
                    wm.updateViewLayout(window, p);
                    if (e.getActionMasked() == MotionEvent.ACTION_UP) save();
                }
                case MotionEvent.ACTION_CANCEL -> save();
            }
            return true;
        }
    }
}
