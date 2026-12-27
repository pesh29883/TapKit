package local.tapkit;

/** A step is one gesture, with either all fingers or one finger in rotation. */
final class TapPlan {
    static final int MIN_MS = 50, MAX_MS = 60000, MAX_POINTS = 10;
    static final int DOWN_MS = 30;
    static final int PAIR_DOWN_MS = 50, BETWEEN_TAPS_MS = 100, MIN_PAIR_GAP_MS = 350;
    final int count, interval;
    final boolean together, pairs;
    private int next;
    private boolean second;

    TapPlan(int count, int interval, boolean together) {
        this(count, interval, together, false);
    }

    TapPlan(int count, int interval, boolean together, boolean pairs) {
        if (count < 1 || count > MAX_POINTS || interval < MIN_MS || interval > MAX_MS)
            throw new IllegalArgumentException("Invalid tap settings");
        this.count = count;
        this.interval = interval;
        this.pairs = pairs;
        this.together = together && !pairs;
    }

    int first() { return together ? 0 : next; }
    int end() { return together ? count : next + 1; }

    int duration() { return pairs ? PAIR_DOWN_MS : DOWN_MS; }
    boolean awaitingSecond() { return second; }

    void advance() {
        if (pairs) second = !second;
        if (!second) next = (next + 1) % count;
    }

    void resetPair() { second = false; }

}
