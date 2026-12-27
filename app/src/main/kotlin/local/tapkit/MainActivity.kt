package local.tapkit

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.*

class MainActivity : Activity() {
    private val store by lazy { SettingsStore(this) }
    private val service get() = TapService.connected
    private lateinit var primary: TextView
    private lateinit var status: TextView
    private lateinit var interval: TextView
    private lateinit var timer: TextView
    private lateinit var hint: TextView
    private lateinit var pause: Switch
    private lateinit var pad: PracticePad
    private val editing = mutableListOf<View>()
    private val modes = linkedMapOf<Pattern, TextView>()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val scroll = ScrollView(this)
        if (android.os.Build.VERSION.SDK_INT < 35) {
            @Suppress("DEPRECATION") // Edge-to-edge is automatic from API 35.
            window.setDecorFitsSystemWindows(false)
        }
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val margin = ((view.width - dp(540)) / 2).coerceAtLeast(0)
            view.setPadding(safe.left + margin, safe.top, safe.right + margin, safe.bottom)
            insets
        }
        val page = column()
        scroll.addView(page, MATCH_PARENT, WRAP_CONTENT)
        val header = row()
        header.addView(ImageView(this).apply { setImageResource(R.drawable.mark) }, dp(40), dp(40))
        header.addView(label("  TapKit", 28, ink, true), flex())
        status = button("", 13) { instructions() }
        header.addView(status)
        page.append(header)
        val patternBox = column().apply {
            background = box(pale, 19)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        for (pair in Pattern.entries.chunked(2)) {
            val line = row()
            pair.forEach { mode ->
                val name = when (mode) {
                    Pattern.SINGLE -> "Single"
                    Pattern.TOGETHER -> "Together"
                    Pattern.ORDERED -> "In order"
                    Pattern.DOUBLE -> "Double tap"
                }
                val choice = button(name, 15) {
                    if (service?.playing != true) {
                        store.save(store.read().copy(pattern = mode))
                        service?.updatePattern(mode)
                        refresh()
                    }
                }
                modes[mode] = choice
                line.addView(choice, flex())
            }
            patternBox.append(line)
        }
        page.append(patternBox, 16)
        hint = label("", 14, muted).apply { setLineSpacing(dp(2).toFloat(), 1f) }
        page.append(hint, 10)
        val options = row()
        interval = button("", 15) { editValue(isTimer = false) }
        timer = button("", 15) { editValue(isTimer = true) }
        for (item in listOf(interval, timer)) {
            item.background = box(Color.WHITE, 16)
            options.addView(item, flex().apply {
                if (item === timer) marginStart = dp(8)
            })
        }
        page.append(options, 12)
        pause = Switch(this).apply {
            setText(R.string.pause)
            setTextColor(ink)
            textSize = 16f
            minHeight = dp(52)
            isChecked = store.read().autoPause
            setOnCheckedChangeListener { _, checked -> store.save(store.read().copy(autoPause = checked)) }
        }
        page.append(pause, 2)
        primary = button("", 17) {
            val s = service
            when {
                s == null -> disclosure()
                s.playing -> s.stop()
                s.visible -> s.hide()
                else -> s.show()
            }
        }.apply {
            setTextColor(Color.WHITE)
            minHeight = dp(56)
        }
        page.append(primary, 4)
        page.append(label("Drag a circle to aim. Press ▶ to start and the red square to stop.", 14, muted), 12)
        pad = PracticePad(this)
        page.addView(pad, LinearLayout.LayoutParams(MATCH_PARENT, dp(178)).apply { topMargin = dp(12) })
        val links = row()
        val help = button("Setup & controls", 14) { instructions() }
        val reset = button("Reset count", 14) { pad.reset() }
        links.addView(help)
        links.addView(Space(this), flex())
        links.addView(reset)
        page.append(links)
        editing.addAll(modes.values)
        editing.addAll(listOf(interval, timer, pause, status, help, reset))
        page.append(label("TapKit " + BuildConfig.VERSION_NAME + "   •   Offline", 12, muted).apply {
            gravity = Gravity.CENTER
        }, 6)
        setContentView(scroll)
    }

    private fun refresh() {
        val s = service
        val running = s?.playing == true
        val setup = store.read()
        status.text = when {
            s == null -> "Set up"
            running -> "Active"
            else -> "Ready"
        }
        status.background = box(if (s == null) 0xffffe9c5.toInt() else mint, 22)
        primary.text = when {
            s == null -> "Enable TapKit"
            running -> "Stop tapping"
            s.visible -> "Hide controls"
            else -> "Show controls"
        }
        primary.background = box(if (running) red else green, 18)
        modes.forEach { (mode, view) ->
            val selected = mode == setup.pattern
            view.isSelected = selected
            view.setTextColor(if (selected) Color.WHITE else ink)
            view.background = box(if (selected) ink else pale, 15)
        }
        hint.text = when (setup.pattern) {
            Pattern.SINGLE -> "Only target 1 taps. Your other targets stay saved."
            Pattern.TOGETHER -> "All targets press at once. Use + and − to adjust the number of targets."
            Pattern.ORDERED -> "One target per interval, in numerical order. The sequence repeats."
            Pattern.DOUBLE -> "Two presses at the same point, then a pause before the next target."
        }
        interval.text = getString(
            if (setup.pattern == Pattern.DOUBLE) R.string.gap_value else R.string.interval_value,
            setup.gapMs
        )
        timer.text = if (setup.timerSeconds == 0) getString(R.string.timer_off)
            else getString(R.string.timer_value, setup.timerSeconds)
        editing.forEach { it.isEnabled = !running }
    }

    private fun disclosure() {
        AlertDialog.Builder(this)
            .setTitle("Allow TapKit to send taps?")
            .setMessage(
                "TapKit uses Android Accessibility to put controls over other apps and press the points you choose after you start playback. It can activate buttons in any app. Stop before switching apps.\n\n" +
                "Auto-pause temporarily uses touch exploration to detect when touches begin and end. It asks Android to pass your touches through. Turn Auto-pause off if gestures feel different.\n\n" +
                "TapKit cannot read window content. It saves settings and target positions on this phone and sends no data over the network. You can disable the service in Accessibility at any time."
            )
            .setPositiveButton("Agree and open settings") { _, _ ->
                service?.hide()
                try {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } catch (_: ActivityNotFoundException) {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun instructions() {
        AlertDialog.Builder(this)
            .setTitle("Using TapKit")
            .setMessage(
                "1. In Accessibility, find Downloaded apps or Installed apps, enable TapKit and return here.\n\n" +
                "2. Choose a mode and press Show controls. Drag the circles onto the practice pad. The dotted grip moves the bar. + restores all targets in Single mode or adds a point in other modes. − removes the last point.\n\n" +
                "3. Press ▶. The red button counts completed Android gestures. Hold the pad to test Auto-pause. The optional timer includes pauses.\n\n" +
                "4. Press the red square to stop and × to hide controls. Turning off the screen closes the controls. Stop before switching apps."
            )
            .setPositiveButton("Accessibility") { _, _ -> disclosure() }
            .setNeutralButton("App info") { _, _ ->
                service?.hide()
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun editValue(isTimer: Boolean) {
        val setup = store.read()
        val pair = setup.pattern == Pattern.DOUBLE
        val min = when {
            isTimer -> 0
            pair -> 350
            else -> 50
        }
        val max = if (isTimer) 86_400 else 60_000
        val title = when {
            isTimer -> "Stop after (seconds)"
            pair -> "Pause between pairs (ms)"
            else -> "Tap interval (ms)"
        }
        val content = column()
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            isSingleLine = true
            setText(getString(R.string.numeric_value, if (isTimer) setup.timerSeconds else setup.gapMs))
            setSelectAllOnFocus(true)
        }
        content.addView(input)
        if (isTimer) content.addView(label("0 keeps tapping until you stop. Pauses count toward the timer.", 14, muted))
        val presets = row()
        val choices = when {
            isTimer -> listOf(0, 30, 60, 300)
            pair -> listOf(350, 500, 750, 1000)
            else -> listOf(100, 250, 500, 1000)
        }
        for (value in choices) {
            presets.addView(button(if (value == 0) "Off" else value.toString(), 14) {
                input.setText(getString(R.string.numeric_value, value))
            }, flex())
        }
        content.addView(presets)
        val dialog = AlertDialog.Builder(this).setTitle(title).setView(content)
            .setNegativeButton("Cancel", null).setPositiveButton("Save", null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val value = input.text.toString().toIntOrNull()
            if (value == null || value !in min..max) input.error = "Enter $min to $max"
            else {
                val current = store.read()
                store.save(if (isTimer) current.copy(timerSeconds = value) else current.copy(intervalMs = value))
                dialog.dismiss()
                refresh()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        TapService.onChange = ::refresh
        refresh()
    }

    override fun onPause() {
        TapService.onChange = null
        super.onPause()
    }

    private fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(18), dp(20), dp(24))
    }

    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun flex() = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
    private fun LinearLayout.append(item: View, gap: Int = 0) {
        addView(item, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(gap) })
    }

    private fun button(text: String, size: Int, action: () -> Unit) =
        label(text, size, green, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(48)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setOnClickListener { action() }
            isFocusable = true
            val style = obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
            foreground = style.getDrawable(0)
            style.recycle()
        }
}
