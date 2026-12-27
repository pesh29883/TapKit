package local.tapkit

/** All events run on the service main thread. A callback cannot release a physical touch. */
class Playback(val plan: TapPlan, firstDue: Long) {
    private var touching = false
    private var sending = false
    private var manual = false
    private var due = firstDue
    private var failures = 0
    var completed = 0
        private set
    val waitingForRelease get() = touching && !sending
    val deadline = plan.setup.timerSeconds.takeIf { it > 0 }?.let { firstDue + it * 1000L }

    fun expired(now: Long) = deadline != null && now >= deadline

    // Null means another event (release, completion or timeout) must wake playback.
    fun delay(now: Long): Long? = if (touching || sending || expired(now)) null else (due - now).coerceAtLeast(0L)

    fun touchStart() {
        touching = true
        manual = !sending
        if (manual) plan.resetPair()
    }

    fun touchEnd(now: Long) {
        if (touching && manual) {
            val grace = if (plan.setup.pattern == Pattern.DOUBLE) TapPlan.RETRY_MS else 150L
            due = maxOf(due, now + grace)
        }
        touching = false
        manual = false
    }

    fun sent(now: Long) {
        check(delay(now) == 0L)
        sending = true
        due = now + plan.setup.intervalMs
    }

    fun finished(success: Boolean, now: Long): Boolean {
        check(sending)
        sending = false
        if (success) {
            failures = 0
            completed++
            plan.advance()
            if (plan.setup.pattern == Pattern.DOUBLE) {
                due = now + if (plan.awaitingSecond) TapPlan.BETWEEN_TAPS_MS else plan.setup.gapMs.toLong()
            }
        } else {
            // A real finger can interrupt an injected stroke before the callback.
            manual = touching
            plan.resetPair()
            due = maxOf(due, now + TapPlan.RETRY_MS)
            failures++
        }
        return failures < 3
    }
}
