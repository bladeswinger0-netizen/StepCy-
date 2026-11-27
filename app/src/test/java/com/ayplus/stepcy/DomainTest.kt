package com.ayplus.stepcy

import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.model.DayRecord
import com.ayplus.stepcy.domain.model.GapReason
import com.ayplus.stepcy.domain.usecase.Estimates
import com.ayplus.stepcy.domain.usecase.Export
import com.ayplus.stepcy.domain.usecase.HistorySummary
import com.ayplus.stepcy.domain.usecase.TrackingStatus
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun day(date: String, steps: Long, goal: Int = 8000) = DayRecord(date, steps, steps * 0.7, goal)

class DomainTest {
    @Test fun distanceCaloriesAndUnits() {
        assertEquals(700.0, Estimates.distanceMeters(1000, 70), 0.001)
        assertEquals(175, Estimates.calories(5000.0, 70))
        assertEquals("5.00 km", Estimates.formatDistance(5000.0, false, Locale.US))
        assertEquals("1.00 mi", Estimates.formatDistance(1609.344, true, Locale.US))
    }

    @Test fun goalProgressBoundaries() {
        assertEquals(1f, Estimates.progress(20_000, 8000), 0f)
        assertEquals(99L, Estimates.percent(7999, 8000))
        assertEquals(100L, Estimates.percent(8000, 8000))
        assertEquals(0L, Estimates.remaining(9000, 8000))
    }

    @Test fun historyKeepsMissingDaysDistinctFromZero() {
        val summary = HistorySummary.build(
            listOf(day("2026-11-22", 9000), day("2026-11-24", 0), day("2026-11-26", 100)),
            today = "2026-11-26",
            rangeDays = 7,
        )
        assertEquals(7, summary.cells.size)
        assertNull(summary.cells.first { it.dateKey == "2026-11-23" }.record)
        assertEquals(0L, summary.cells.first { it.dateKey == "2026-11-24" }.record?.steps)
        assertEquals(4500L, summary.averageSteps) // today excluded
        assertEquals("2026-11-22", summary.bestDay?.dateKey)
        assertEquals(1, summary.goalDays)
    }

    @Test fun emptyHistory() {
        val summary = HistorySummary.build(emptyList(), "2026-11-26", 30)
        assertNull(summary.averageSteps)
        assertNull(summary.bestDay)
        assertEquals(0, summary.recordedDays)
    }

    @Test fun exportIsLocaleIndependent() {
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
        try {
            val csv = Export.csv(listOf(day("2026-11-26", 1000)))
            assertTrue(csv.contains("2026-11-26,1000,700.0,8000,phone_sensor,1"))
            val json = Export.json(
                listOf(day("2026-11-26", 1000)),
                listOf(DataGap(0, 1000, null, GapReason.REBOOT)),
                0, "1.0.0",
            )
            assertTrue(json.contains("\"distanceMetersEstimate\":700.0"))
            assertTrue(json.contains("\"steps\":null"))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test fun trackingStatusNeverClaimsMoreThanIsTrue() {
        fun s(sensor: Boolean = true, perm: Boolean = true, on: Boolean = true, run: Boolean = true,
              fail: Boolean = false, read: Boolean = true) =
            TrackingStatus.resolve(sensor, perm, on, run, fail, read)
        assertEquals(TrackingStatus.NO_SENSOR, s(sensor = false))
        assertEquals(TrackingStatus.NEEDS_PERMISSION, s(perm = false))
        assertEquals(TrackingStatus.PAUSED, s(on = false))
        assertEquals(TrackingStatus.SENSOR_ERROR, s(fail = true, run = false))
        assertEquals(TrackingStatus.STOPPED, s(run = false))
        assertEquals(TrackingStatus.WAITING, s(read = false))
        assertEquals(TrackingStatus.TRACKING, s())
    }
}
