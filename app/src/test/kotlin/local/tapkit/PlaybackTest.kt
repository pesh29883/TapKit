package local.tapkit

import org.junit.Assert.*
import org.junit.Test

class PlaybackTest {
    private val plan = TapPlan(3, Setup(Pattern.ORDERED))
    private val gate = Playback(plan, 450)
    private fun pairs(ms: Int = 100) = Playback(TapPlan(2, Setup(Pattern.DOUBLE, ms)), 0)

    @Test fun togetherIncludesAllPointsEveryTime() {
        val all = TapPlan(10, Setup(Pattern.TOGETHER))
        repeat(12) {
            assertEquals(0..9, all.indices)
            all.advance()
        }
    }

    @Test fun orderedWraps() {
        repeat(12) {
            assertEquals(it % 3, plan.indices.single())
            plan.advance()
        }
    }

    @Test fun onePointWorksInAllModes() {
        Pattern.entries.forEach {
            val single = TapPlan(1, Setup(it))
            repeat(4) {
                single.advance()
                assertEquals(0..0, single.indices)
            }
        }
    }

    @Test fun singlePreservesAndIgnoresTheExtraPoints() {
        val single = TapPlan(5, Setup())
        repeat(12) {
            assertEquals(0..0, single.indices)
            single.advance()
        }
        assertEquals(5, single.count)
    }

    @Test fun restoresV11PreferencesAndPrefersExplicitMode() {
        assertEquals(Pattern.SINGLE, Setup.restoreMode(null, null, false))
        assertEquals(Pattern.TOGETHER, Setup.restoreMode(null, true, false))
        assertEquals(Pattern.ORDERED, Setup.restoreMode(null, false, false))
        assertEquals(Pattern.DOUBLE, Setup.restoreMode(null, false, true))
        assertEquals(Pattern.SINGLE, Setup.restoreMode("SINGLE", false, true))
    }

    @Test fun delayUsesStartTimeAndNeverOverlaps() {
        assertEquals(10L, gate.delay(440))
        gate.sent(450)
        assertNull(gate.delay(760))
        gate.finished(true, 770)
        assertEquals(0L, gate.delay(770))
        gate.sent(770)
        gate.finished(true, 813)
        assertEquals(207L, gate.delay(813))
    }

    @Test fun pauseForEntireHoldAndLeaveReleaseMargin() {
        gate.sent(450)
        gate.finished(true, 480)
        gate.touchStart()
        assertNull(gate.delay(50_000))
        assertEquals(1, plan.indices.single())
        gate.touchEnd(50_000)
        assertEquals(150L, gate.delay(50_000))
        gate.touchStart()
        assertNull(gate.delay(51_000))
        gate.touchEnd(51_000)
        assertEquals(0L, gate.delay(51_150))
    }

    @Test fun touchDuringStartupAlsoPauses() {
        gate.touchStart()
        assertNull(gate.delay(1000))
        gate.touchEnd(1000)
        assertEquals(0L, gate.delay(1150))
    }

    @Test fun cancelledStrokeWaitsForFingerAndRetriesSameTarget() {
        gate.sent(450)
        gate.touchStart()
        gate.finished(false, 470)
        assertNull(gate.delay(4000))
        gate.touchEnd(4000)
        assertEquals(150L, gate.delay(4000))
        assertEquals(0, plan.indices.single())
    }

    @Test fun ownTouchEventsDoNotSlowTheInterval() {
        gate.sent(450)
        gate.touchStart()
        gate.touchEnd(480)
        gate.finished(true, 490)
        assertEquals(210L, gate.delay(490))
        gate.sent(700)
        gate.touchStart()
        gate.finished(true, 730)
        assertNull(gate.delay(731))
        gate.touchEnd(732)
        assertEquals(218L, gate.delay(732))
    }

    @Test fun repeatedCancellationsStopPlayback() {
        repeat(3) {
            gate.sent(450L + 500 * it)
            assertEquals(it < 2, gate.finished(false, 460L + 500 * it))
        }
    }

    @Test fun invalidSettingsAreRejected() {
        listOf(0, 11).forEach { assertThrows(IllegalArgumentException::class.java) { TapPlan(it, Setup()) } }
        listOf(49, 60_001).forEach { assertThrows(IllegalArgumentException::class.java) { Setup(intervalMs = it) } }
        listOf(-1, 86_401).forEach { assertThrows(IllegalArgumentException::class.java) { Setup(timerSeconds = it) } }
    }

    @Test fun pairUsesTwoSeparatePressesAtTheSamePoint() {
        val run = pairs(500)
        run.sent(0)
        run.touchStart()
        run.touchEnd(50)
        run.finished(true, 55)
        assertTrue(run.plan.awaitingSecond)
        assertEquals(0, run.plan.indices.single())
        assertEquals(100L, run.delay(55))
        run.sent(155)
        run.touchStart()
        run.finished(true, 205)
        assertTrue(run.waitingForRelease)
        run.touchEnd(206)
        assertFalse(run.plan.awaitingSecond)
        assertEquals(1, run.plan.indices.single())
        assertEquals(2, run.completed)
        assertEquals(499L, run.delay(206))
    }

    @Test fun fingerBetweenPressesRestartsThePairAfterRelease() {
        val run = pairs()
        run.sent(0)
        run.finished(true, 50)
        run.touchStart()
        assertFalse(run.plan.awaitingSecond)
        assertNull(run.delay(2000))
        run.touchEnd(2000)
        assertEquals(350L, run.delay(2000))
        run.sent(2350)
        run.finished(true, 2400)
        assertEquals(0, run.plan.indices.single())
        assertTrue(run.plan.awaitingSecond)
    }

    @Test fun cancelledSecondPressDoesNotCountOrAdvance() {
        val run = pairs(250)
        run.sent(0)
        run.finished(true, 50)
        run.sent(150)
        run.finished(false, 170)
        assertEquals(1, run.completed)
        assertEquals(0, run.plan.indices.single())
        assertFalse(run.plan.awaitingSecond)
        assertEquals(350L, run.delay(170))
    }

    @Test fun pairsKeepAGapEvenWithFastSingleTapSetting() {
        val run = pairs(50)
        run.sent(0)
        run.finished(true, 50)
        run.sent(150)
        run.finished(true, 200)
        assertEquals(350L, run.delay(200))
    }

    @Test fun timerExpiresDuringAHold() {
        val run = Playback(TapPlan(1, Setup(timerSeconds = 5)), 450)
        assertEquals(5450L, run.deadline)
        run.touchStart()
        assertTrue(run.expired(5450))
        run.touchEnd(5500)
        assertNull(run.delay(5900))
    }

    @Test fun timerBlocksSecondPressAfterDeadline() {
        val run = Playback(TapPlan(1, Setup(Pattern.DOUBLE, timerSeconds = 1)), 0)
        run.sent(950)
        run.finished(true, 1000)
        assertNull(run.delay(1100))
        assertFalse(gate.expired(99_000_000))
    }
}
