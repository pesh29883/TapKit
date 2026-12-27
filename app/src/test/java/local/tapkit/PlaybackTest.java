package local.tapkit;

import org.junit.Test;
import static org.junit.Assert.*;

public class PlaybackTest {
    private final TapPlan plan = new TapPlan(3, 250, false);
    private final Playback gate = new Playback(plan, 450);

    @Test public void togetherIncludesAllPointsEveryTime() {
        TapPlan all = new TapPlan(10, 100, true);
        for (int i = 0; i < 12; i++) {
            assertEquals(0, all.first());
            assertEquals(10, all.end());
            all.advance();
        }
    }

    @Test public void orderedAdvancesOneAtATimeAndWraps() {
        for (int i = 0; i < 12; i++) {
            assertEquals(i % 3, plan.first());
            assertEquals(i % 3 + 1, plan.end());
            plan.advance();
        }
    }

    @Test public void onePointIsValidInEitherMode() {
        for (boolean together : new boolean[]{true, false}) {
            TapPlan single = new TapPlan(1, 50, together);
            single.advance();
            assertEquals(0, single.first());
            assertEquals(1, single.end());
        }
    }

    @Test public void delayUsesStartTimeAndNeverOverlaps() {
        assertEquals(10, gate.delay(440));
        gate.sent(450);
        assertEquals(-1, gate.delay(760));
        gate.finished(true, 770);
        assertEquals(0, gate.delay(770));
        gate.sent(770);
        gate.finished(true, 813);
        assertEquals(207, gate.delay(813));
    }

    @Test public void pauseForEntireHoldThenLeaveReleaseMargin() {
        gate.sent(450);
        gate.finished(true, 480);
        gate.touchStart();
        assertEquals(-1, gate.delay(50000));
        assertEquals(1, plan.first());
        gate.touchEnd(50000);
        assertEquals(150, gate.delay(50000));
        gate.touchStart();
        assertEquals(-1, gate.delay(51000));
        gate.touchEnd(51000);
        assertEquals(0, gate.delay(51150));
    }

    @Test public void touchDuringStartupAlsoPauses() {
        gate.touchStart();
        assertEquals(-1, gate.delay(1000));
        gate.touchEnd(1000);
        assertEquals(0, gate.delay(1150));
    }

    @Test public void cancelledStrokeWaitsForFingerAndRetriesSameTarget() {
        gate.sent(450);
        gate.touchStart();
        gate.finished(false, 470);
        assertEquals(-1, gate.delay(4000));
        gate.touchEnd(4000);
        assertEquals(150, gate.delay(4000));
        assertEquals(0, plan.first());
    }

    @Test public void ownTouchEventsDoNotSlowTheInterval() {
        gate.sent(450);
        gate.touchStart();
        gate.touchEnd(480);
        gate.finished(true, 490);
        assertEquals(210, gate.delay(490));
        gate.sent(700);
        gate.touchStart();
        gate.finished(true, 730);
        assertEquals(-1, gate.delay(731));
        gate.touchEnd(732);
        assertEquals(218, gate.delay(732));
    }

    @Test public void repeatedCancellationsStopPlayback() {
        for (int i = 0; i < 3; i++) {
            gate.sent(450 + 500 * i);
            assertEquals(i < 2, gate.finished(false, 460 + 500 * i));
        }
    }

    @Test public void invalidSettingsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new TapPlan(0, 250, true));
        assertThrows(IllegalArgumentException.class, () -> new TapPlan(11, 250, true));
        assertThrows(IllegalArgumentException.class, () -> new TapPlan(2, 49, true));
        assertThrows(IllegalArgumentException.class, () -> new TapPlan(2, 60001, true));
    }

    @Test public void pairUsesTwoSeparatePressesAtTheSamePoint() {
        TapPlan pair = new TapPlan(2, 500, true, true);
        Playback playback = new Playback(pair, 0);
        assertEquals(0, pair.first());
        assertEquals(1, pair.end());
        playback.sent(0);
        playback.touchStart();
        playback.touchEnd(50);
        playback.finished(true, 55);
        assertTrue(pair.awaitingSecond());
        assertEquals(0, pair.first());
        assertEquals(100, playback.delay(55));
        playback.sent(155);
        playback.touchStart();
        playback.finished(true, 205);
        assertTrue(playback.waitingForRelease());
        playback.touchEnd(206);
        assertFalse(pair.awaitingSecond());
        assertEquals(1, pair.first());
        assertEquals(2, pair.end());
        assertEquals(2, playback.completed());
        assertEquals(499, playback.delay(206));
    }

    @Test public void fingerBetweenPressesRestartsThePairAfterRelease() {
        TapPlan pair = new TapPlan(2, 100, false, true);
        Playback playback = new Playback(pair, 0);
        playback.sent(0);
        playback.finished(true, 50);
        playback.touchStart();
        assertFalse(pair.awaitingSecond());
        assertEquals(-1, playback.delay(2000));
        playback.touchEnd(2000);
        assertEquals(350, playback.delay(2000));
        playback.sent(2350);
        playback.finished(true, 2400);
        assertEquals(0, pair.first());
        assertTrue(pair.awaitingSecond());
    }

    @Test public void cancelledSecondPressDoesNotCountOrAdvance() {
        TapPlan pair = new TapPlan(2, 250, false, true);
        Playback playback = new Playback(pair, 0);
        playback.sent(0);
        playback.finished(true, 50);
        playback.sent(150);
        playback.finished(false, 170);
        assertEquals(1, playback.completed());
        assertEquals(0, pair.first());
        assertFalse(pair.awaitingSecond());
        assertEquals(350, playback.delay(170));
    }

    @Test public void pairsKeepAGapEvenWithTheFastestSingleTapSetting() {
        TapPlan pair = new TapPlan(1, 50, false, true);
        Playback playback = new Playback(pair, 0);
        playback.sent(0);
        playback.finished(true, 50);
        playback.sent(150);
        playback.finished(true, 200);
        assertEquals(350, playback.delay(200));
        assertEquals(0, pair.first());
    }
}
