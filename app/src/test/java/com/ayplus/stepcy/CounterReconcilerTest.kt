package com.ayplus.stepcy

import com.ayplus.stepcy.domain.model.Checkpoint
import com.ayplus.stepcy.domain.model.CounterReading
import com.ayplus.stepcy.domain.model.GapReason
import com.ayplus.stepcy.tracking.CounterReconciler
import com.ayplus.stepcy.tracking.Decision
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val IST: ZoneId = ZoneId.of("Asia/Kolkata")

/** Wall time in [zone] with a matching elapsedRealtime value. */
private fun wall(text: String, zone: ZoneId = IST) =
    LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

private val BOOT_WALL = wall("2026-11-01T00:00:00")
private fun elapsed(wallMs: Long) = (wallMs - BOOT_WALL) * 1_000_000

private fun reading(
    raw: Long,
    at: String,
    session: String = "s1",
    boot: Int = 5,
    deliveredAt: String = at,
    zone: ZoneId = IST,
) = CounterReading(
    raw = raw,
    eventElapsedNanos = elapsed(wall(at, zone)),
    nowElapsedNanos = elapsed(wall(deliveredAt, zone)),
    nowWallMs = wall(deliveredAt, zone),
    bootId = boot,
    sessionId = session,
)

private fun checkpoint(raw: Long, at: String, session: String = "s1", boot: Int = 5) = Checkpoint(
    bootId = boot,
    sessionId = session,
    lastRaw = raw,
    lastElapsedNanos = elapsed(wall(at)),
    lastWallMs = wall(at),
    lastDateKey = at.substring(0, 10),
    lastIngestWallMs = wall(at),
)

class CounterReconcilerTest {
    private fun run(old: Checkpoint?, r: CounterReading, zone: ZoneId = IST) =
        CounterReconciler.reconcile(old, r, zone)

    @Test fun firstReadingIsBaselineAndCreditsNothing() {
        val d = run(null, reading(4_000, "2026-11-26T09:00:00")) as Decision.Baseline
        assertEquals(4_000, d.checkpoint.lastRaw)
        assertNull(d.gap)
    }

    @Test fun singleAndMultipleStepDeltas() {
        val one = run(checkpoint(100, "2026-11-26T09:00:00"), reading(101, "2026-11-26T09:00:05")) as Decision.Credit
        assertEquals(1, one.steps)
        val many = run(one.checkpoint, reading(151, "2026-11-26T09:01:00")) as Decision.Credit
        assertEquals(50, many.steps)
    }

    @Test fun duplicateReadingCreditsNothing() {
        val old = checkpoint(100, "2026-11-26T09:00:00")
        assertTrue(run(old, reading(100, "2026-11-26T09:00:00")) is Decision.Observe)
    }

    @Test fun outOfOrderReadingIsIgnoredNotTreatedAsReset() {
        val old = checkpoint(200, "2026-11-26T09:10:00")
        assertEquals(Decision.Ignore, run(old, reading(150, "2026-11-26T09:05:00", deliveredAt = "2026-11-26T09:11:00")))
    }

    @Test fun invalidRawIsIgnored() {
        assertEquals(Decision.Ignore, run(null, reading(-1, "2026-11-26T09:00:00")))
    }

    @Test fun counterResetStartsNewBaselineWithoutCrediting() {
        val old = checkpoint(9_000, "2026-11-26T09:00:00")
        val d = run(old, reading(12, "2026-11-26T09:05:00")) as Decision.Baseline
        assertEquals(GapReason.COUNTER_RESET, d.gap?.reason)
        assertEquals(12, d.checkpoint.lastRaw)
    }

    @Test fun rebootIsDetectedEvenWhenNewRawIsLarger() {
        val old = checkpoint(100, "2026-11-26T09:00:00", boot = 5)
        val d = run(old, reading(5_000, "2026-11-26T18:00:00", session = "s2", boot = 6)) as Decision.Baseline
        assertEquals(GapReason.REBOOT, d.gap?.reason)
        assertNull(d.gap?.steps)
    }

    @Test fun unknownBootIdUsesElapsedTimeGoingBackwards() {
        val old = checkpoint(100, "2026-11-26T09:00:00", boot = -1)
        val r = reading(500, "2026-11-26T10:00:00", boot = -1).copy(
            eventElapsedNanos = 1_000, nowElapsedNanos = 2_000,
        )
        assertEquals(GapReason.REBOOT, (run(old, r) as Decision.Baseline).gap?.reason)
    }

    @Test fun continuousListeningAcrossMidnightCreditsTheEventDay() {
        val old = checkpoint(100, "2026-11-26T22:00:00")
        val d = run(old, reading(108, "2026-11-27T07:00:00")) as Decision.Credit
        assertEquals("2026-11-27", d.dateKey)
        assertEquals(8, d.steps)
    }

    @Test fun sameDayResumeAfterProcessDeathRecoversDelta() {
        val old = checkpoint(100, "2026-11-26T09:00:00", session = "s1")
        val d = run(old, reading(900, "2026-11-26T15:00:00", session = "s2")) as Decision.Credit
        assertEquals(800, d.steps)
    }

    @Test fun resumeAcrossDaysIsUnresolvedNotDumpedOnToday() {
        val old = checkpoint(100, "2026-11-23T20:00:00", session = "s1")
        val d = run(old, reading(12_100, "2026-11-26T08:00:00", session = "s2")) as Decision.Unresolved
        assertEquals(12_000L, d.gap.steps)
        assertEquals(GapReason.SPANS_DAYS, d.gap.reason)
        assertEquals(12_100, d.checkpoint.lastRaw)
    }

    @Test fun lateDeliveryUsesLastStepTimestamp() {
        // Walked yesterday evening after the process died; app reopened this morning.
        val old = checkpoint(100, "2026-11-25T18:00:00", session = "s1")
        val d = run(
            old,
            reading(600, "2026-11-25T22:30:00", session = "s2", deliveredAt = "2026-11-26T07:00:00"),
        ) as Decision.Credit
        assertEquals("2026-11-25", d.dateKey)
        assertEquals(500, d.steps)
    }

    @Test fun unchangedCounterOnResumeAdvancesTheKnownTime() {
        val old = checkpoint(100, "2026-11-25T22:00:00", session = "s1")
        val observed = run(
            old,
            reading(100, "2026-11-25T22:00:00", session = "s2", deliveredAt = "2026-11-26T07:00:00"),
        ) as Decision.Observe
        assertEquals("2026-11-26", observed.dateKey)
        assertEquals("2026-11-26", observed.checkpoint.lastDateKey)
        val next = run(observed.checkpoint, reading(130, "2026-11-26T07:05:00", session = "s2")) as Decision.Credit
        assertEquals("2026-11-26", next.dateKey)
    }

    @Test fun wallClockMovedBackNeverProducesNegativeSteps() {
        val old = checkpoint(100, "2026-11-26T09:00:00")
        val r = reading(140, "2026-11-26T09:05:00").copy(nowWallMs = wall("2026-11-20T09:05:00"))
        val d = run(old, r) as Decision.Credit
        assertEquals(40, d.steps)
        assertEquals("2026-11-20", d.dateKey)
    }

    @Test fun impossibleEventTimestampFallsBackToNow() {
        val old = checkpoint(100, "2026-11-26T09:00:00")
        val r = reading(110, "2026-11-26T09:05:00").copy(eventElapsedNanos = Long.MAX_VALUE)
        assertEquals("2026-11-26", (run(old, r) as Decision.Credit).dateKey)
    }

    @Test fun dayKeyFollowsTheZoneInEffect() {
        val old = checkpoint(100, "2026-11-26T23:00:00")
        // 00:30 IST on the 27th is still the 26th in London.
        val d = run(old, reading(110, "2026-11-27T00:30:00"), ZoneId.of("Europe/London")) as Decision.Credit
        assertEquals("2026-11-26", d.dateKey)
    }

    @Test fun daylightSavingChangeKeepsOneDay() {
        val zone = ZoneId.of("Europe/London")
        val before = wall("2026-10-25T00:30:00", zone)
        val old = checkpoint(100, "2026-10-25T00:30:00").copy(
            lastElapsedNanos = elapsed(before), lastWallMs = before,
        )
        val d = run(old, reading(400, "2026-10-25T03:00:00", session = "s2", zone = zone), zone) as Decision.Credit
        assertEquals("2026-10-25", d.dateKey)
    }

    @Test fun bigJumpAfterSilenceAcrossMidnightIsUnresolved() {
        val old = checkpoint(100, "2026-11-26T23:30:00")
        val d = run(old, reading(2_100, "2026-11-27T00:20:00")) as Decision.Unresolved
        assertEquals(2_000L, d.gap.steps)
    }

    @Test fun walkingStraightThroughMidnightStillCredits() {
        val old = checkpoint(100, "2026-11-26T23:59:55")
        assertTrue(run(old, reading(900, "2026-11-27T00:00:05")) is Decision.Credit)
    }
}
