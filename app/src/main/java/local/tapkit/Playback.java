package local.tapkit;

/**
 * Single-threaded gesture gate. Android can report our synthetic touches too.
 * A gesture callback never clears a touch. Only an interaction end can do that.
 */
final class Playback {
    final TapPlan plan;
    private boolean touching, sending, manual;
    private long due;
    private int failures;
    private int completed;

    Playback(TapPlan plan, long firstDue) {
        this.plan = plan;
        due = firstDue;
    }

    long delay(long now) {
        if (touching || sending) return -1;
        return Math.max(0, due - now);
    }

    void touchStart() {
        touching = true;
        manual = !sending;
        if (manual) plan.resetPair();
    }

    void touchEnd(long now) {
        if (touching && manual)
            due = Math.max(due, now + (plan.pairs ? TapPlan.MIN_PAIR_GAP_MS : 150));
        touching = false;
        manual = false;
    }

    void sent(long now) {
        sending = true;
        due = now + plan.interval;
    }

    int completed() { return completed; }
    boolean waitingForRelease() { return touching && !sending; }

    boolean finished(boolean success, long now) {
        sending = false;
        if (success) {
            failures = 0;
            completed++;
            plan.advance();
            if (plan.pairs) {
                // Start the gap after release. Never queue the second press ahead of a real touch.
                due = now + (plan.awaitingSecond() ? TapPlan.BETWEEN_TAPS_MS
                        : Math.max(plan.interval, TapPlan.MIN_PAIR_GAP_MS));
            }
        } else {
            // A real finger can interrupt an injected stroke before its callback.
            manual = touching;
            plan.resetPair();
            due = Math.max(due, now + 350);
            failures++;
        }
        return failures < 3;
    }
}
