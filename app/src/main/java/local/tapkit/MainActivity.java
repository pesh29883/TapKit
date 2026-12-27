package local.tapkit;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import static android.view.ViewGroup.LayoutParams.*;
import static local.tapkit.Ui.*;

public final class MainActivity extends Activity {
    private SharedPreferences data;
    private TextView primary, together, sequence, pairs, status, interval, timingLabel, help, reset;
    private Switch pause;
    private PracticePad pad;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        data = getSharedPreferences("setup", MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        getWindow().setDecorFitsSystemWindows(false);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout());
            int margin = Math.max(0, (v.getWidth() - dp(this, 540)) / 2);
            v.setPadding(i.left + margin, i.top, i.right + margin, i.bottom);
            return insets;
        });
        LinearLayout page = column();
        scroll.addView(page, MATCH_PARENT, WRAP_CONTENT);
        LinearLayout top = row();
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.mark);
        top.addView(icon, d(39), d(39));
        TextView title = label(this, "  TapKit", 28, INK, true);
        top.addView(title, flex());
        status = button("", 13, v -> instructions());
        top.addView(status);
        append(page, top, 0);

        LinearLayout timing = row();
        timingLabel = label(this, "", 17, INK, true);
        timing.addView(timingLabel, flex());
        interval = button("", 16, v -> editInterval());
        interval.setBackground(box(this, WHITE, 15));
        timing.addView(interval);
        append(page, timing, 20);

        LinearLayout pattern = row();
        pattern.setBackground(box(this, PALE, 18));
        pattern.setPadding(d(4), d(4), d(4), d(4));
        together = button("Together", 14, v -> setPattern(true, false));
        sequence = button("In order", 14, v -> setPattern(false, false));
        pairs = button("Double tap", 14, v -> setPattern(false, true));
        pattern.addView(together, flex());
        pattern.addView(sequence, flex());
        pattern.addView(pairs, flex());
        append(page, pattern, 12);

        pause = new Switch(this);
        pause.setText(R.string.pause);
        pause.setTextColor(INK);
        pause.setTextSize(16);
        pause.setMinHeight(d(48));
        pause.setChecked(data.getBoolean("pause", true));
        pause.setOnCheckedChangeListener((v, checked) -> data.edit().putBoolean("pause", checked).apply());
        append(page, pause, 8);

        TextView hint = label(this, "Try one target on the pad. The red button counts gestures Android completed. Hold the pad to test auto-pause.", 14, MUTED, false);
        hint.setLineSpacing(d(2), 1);
        append(page, hint, 0);
        pad = new PracticePad(this);
        LinearLayout.LayoutParams testArea = new LinearLayout.LayoutParams(MATCH_PARENT, d(184));
        testArea.topMargin = d(14);
        page.addView(pad, testArea);
        LinearLayout links = row();
        help = button("Setup & controls", 14, v -> instructions());
        reset = button("Reset count", 14, v -> pad.reset());
        links.addView(help);
        links.addView(new Space(this), flex());
        links.addView(reset);
        append(page, links, 0);

        primary = button("", 17, v -> {
            TapService service = TapService.connected;
            if (service == null) { instructions(); return; }
            if (service.playing()) service.stop();
            else if (service.visible()) service.hide();
            else service.show();
        });
        primary.setMinHeight(d(56));
        primary.setTextColor(WHITE);
        append(page, primary, 10);
        TextView guide = label(this, "Drag a target to aim. Use + for more. Press ▶ to start and the red square to stop.", 14, MUTED, false);
        guide.setGravity(Gravity.CENTER);
        guide.setLineSpacing(d(2), 1);
        append(page, guide, 14);
        setContentView(scroll);
    }

    private void setPattern(boolean all, boolean doubleTap) {
        data.edit().putBoolean("together", all).putBoolean("pairs", doubleTap).apply();
        refresh();
    }

    private void refresh() {
        TapService s = TapService.connected;
        boolean running = s != null && s.playing();
        status.setText(s == null ? "Set up" : running ? "Active" : "Ready");
        status.setBackground(box(this, s == null ? 0xffffe9c5 : MINT, 22));
        primary.setText(s == null ? "Enable TapKit" : running ? "Stop tapping" :
                s.visible() ? "Hide controls" : "Show controls");
        primary.setBackground(box(this, running ? RED : GREEN, 18));
        boolean all = data.getBoolean("together", true);
        boolean doubleTap = data.getBoolean("pairs", false);
        int ms = data.getInt("interval", 250);
        timingLabel.setText(doubleTap ? R.string.pair_gap : R.string.interval_label);
        interval.setText(getString(R.string.interval, doubleTap ? Math.max(TapPlan.MIN_PAIR_GAP_MS, ms) : ms));
        for (TextView v : new TextView[]{together, sequence, pairs}) {
            boolean selected = v == (doubleTap ? pairs : all ? together : sequence);
            v.setSelected(selected);
            v.setTextColor(selected ? WHITE : INK);
            v.setBackground(box(this, selected ? INK : PALE, 15));
        }
        for (View v : new View[]{interval, together, sequence, pairs, pause, status, help, reset})
            v.setEnabled(!running);
    }

    private void instructions() {
        String body = "1. In Accessibility, find Downloaded apps → TapKit and turn it on. Return here and tap Show controls.\n\n"
                + "2. Open your app. Drag the circles to aim, + to add, − to remove the last one. Drag the dotted grip to move the bar.\n\n"
                + "3. Together taps every point at once. In order taps one per interval. Double tap taps twice at one point before moving to the next. Press ▶ to run. Press the red square to stop and × to close. Stop before switching apps.\n\n"
                + "Auto-pause uses Android touch exploration only during playback. It requests that touches pass through to your app and waits for release. If touches act differently, stop and turn Auto-pause off.\n\n"
                + "TapKit sends gestures without reading screen content. Settings stay on this phone.\n\n"
                + "If Android restricts access, review App info → ⋮ → Allow restricted settings. Only approve an APK you trust.";
        new AlertDialog.Builder(this).setTitle("Set up TapKit").setMessage(body)
                .setPositiveButton("Accessibility", (dialog, which) -> {
                    if (TapService.connected != null) TapService.connected.hide();
                    try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                    catch (ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                }).setNeutralButton("App info", (dialog, which) ->
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName()))))
                .setNegativeButton("Close", null).show();
    }

    private void editInterval() {
        boolean doubleTap = data.getBoolean("pairs", false);
        int min = doubleTap ? TapPlan.MIN_PAIR_GAP_MS : TapPlan.MIN_MS;
        LinearLayout content = column();
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine();
        input.setText(String.valueOf(Math.max(min, data.getInt("interval", 250))));
        input.setSelectAllOnFocus(true);
        content.addView(input);
        LinearLayout presets = row();
        for (int n : doubleTap ? new int[]{350, 500, 750, 1000} : new int[]{100, 250, 500, 1000})
            presets.addView(button(String.valueOf(n), 14, v -> input.setText(String.valueOf(n))), flex());
        content.addView(presets);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(doubleTap ? "Pause between pairs (ms)" : "Interval in milliseconds")
                .setView(content).setNegativeButton("Cancel", null).setPositiveButton("Save", null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int ms;
            try { ms = Integer.parseInt(input.getText().toString()); }
            catch (NumberFormatException e) { ms = 0; }
            if (ms < min || ms > TapPlan.MAX_MS) {
                input.setError("Enter " + min + " to 60000");
                return;
            }
            data.edit().putInt("interval", ms).apply();
            dialog.dismiss();
            refresh();
        });
    }

    @Override protected void onResume() {
        super.onResume();
        TapService.changed = this::refresh;
        refresh();
    }

    @Override protected void onPause() {
        TapService.changed = null;
        super.onPause();
    }

    private int d(int value) { return dp(this, value); }
    private LinearLayout column() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(d(20), d(18), d(20), d(24));
        return col;
    }
    private LinearLayout row() {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        return line;
    }
    private LinearLayout.LayoutParams flex() { return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1); }
    private void append(LinearLayout col, View item, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = d(gap);
        col.addView(item, lp);
    }
    private TextView button(String text, int size, View.OnClickListener click) {
        TextView b = label(this, text, size, GREEN, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(d(44));
        b.setPadding(d(10), d(6), d(10), d(6));
        b.setOnClickListener(click);
        b.setFocusable(true);
        return b;
    }
}
