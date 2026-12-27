package local.tapkit

enum class Pattern { SINGLE, TOGETHER, ORDERED, DOUBLE }

data class Setup(
    val pattern: Pattern = Pattern.SINGLE,
    val intervalMs: Int = 250,
    val autoPause: Boolean = true,
    val timerSeconds: Int = 0
) {
    init {
        require(intervalMs in 50..60_000)
        require(timerSeconds in 0..86_400)
    }

    val gapMs get() = if (pattern == Pattern.DOUBLE) intervalMs.coerceAtLeast(350) else intervalMs
    val durationMs get() = if (pattern == Pattern.DOUBLE) 50L else 30L

    companion object {
        // A missing mode on an existing install means the old two-boolean format.
        fun restoreMode(saved: String?, together: Boolean?, pairs: Boolean): Pattern =
            Pattern.entries.find { it.name == saved } ?: when {
                pairs -> Pattern.DOUBLE
                together == true -> Pattern.TOGETHER
                together == false -> Pattern.ORDERED
                else -> Pattern.SINGLE
            }
    }
}

/** One step corresponds to one Android gesture, with one or more simultaneous contacts. */
class TapPlan(val count: Int, val setup: Setup) {
    init { require(count in 1..MAX_POINTS) }

    private var next = 0
    var awaitingSecond = false
        private set

    val indices: IntRange
        get() = when (setup.pattern) {
            Pattern.TOGETHER -> 0 until count
            Pattern.SINGLE -> 0..0
            else -> next..next
        }

    fun advance() {
        if (setup.pattern == Pattern.DOUBLE) awaitingSecond = !awaitingSecond
        if (!awaitingSecond) next = (next + 1) % count
    }

    fun resetPair() { awaitingSecond = false }

    companion object {
        const val MAX_POINTS = 10
        const val BETWEEN_TAPS_MS = 100L
        const val RETRY_MS = 350L
    }
}
