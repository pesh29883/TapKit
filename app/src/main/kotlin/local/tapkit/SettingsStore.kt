package local.tapkit

import android.content.Context

internal class SettingsStore(context: Context) {
    private val data = context.getSharedPreferences("setup", Context.MODE_PRIVATE)

    fun read(): Setup = Setup(
        Setup.restoreMode(
            data.getString("pattern", null),
            if (data.contains("together")) data.getBoolean("together", true) else null,
            data.getBoolean("pairs", false)
        ),
        data.getInt("interval", 250).coerceIn(50, 60_000),
        data.getBoolean("pause", true),
        data.getInt("timer", 0).coerceIn(0, 86_400)
    )

    fun save(value: Setup) {
        data.edit()
            .putString("pattern", value.pattern.name)
            .putInt("interval", value.intervalMs)
            .putBoolean("pause", value.autoPause)
            .putInt("timer", value.timerSeconds)
            .apply()
    }
}
