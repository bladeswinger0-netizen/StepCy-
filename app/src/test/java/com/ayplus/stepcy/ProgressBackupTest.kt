package com.ayplus.stepcy

import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.model.DayRecord
import com.ayplus.stepcy.domain.model.GapReason
import com.ayplus.stepcy.domain.usecase.Backup
import com.ayplus.stepcy.domain.usecase.Export
import com.ayplus.stepcy.domain.usecase.Progress
import java.time.DayOfWeek
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun d(date: String, steps: Long) = DayRecord(date, steps, steps * 0.7, 8000)

class ProgressBackupTest {
    @Test fun streakSurvivesAnUnfinishedTodayButNotAMissingDay() {
        val days = listOf(d("2026-11-20", 9000), d("2026-11-21", 9000), d("2026-11-22", 9000),
            d("2026-11-25", 9000), d("2026-11-26", 8000), d("2026-11-27", 10))
        val s = Progress.streaks(days, "2026-11-27")
        assertEquals(2, s.current)
        assertEquals(3, s.longest)
        assertEquals(0, Progress.streaks(days, "2026-11-29").current)
    }

    @Test fun milestonesCarryTheDateFirstReached() {
        val m = Progress.milestones(listOf(d("2026-11-02", 60_000), d("2026-11-01", 50_000)))
            .associate { it.title to it.reachedOn }
        assertEquals("2026-11-01", m["First daily goal"])
        assertEquals("2026-11-02", m["100,000 steps in total"])
        assertNull(m["3 goal days in a row"])
    }

    @Test fun insightsNeedEnoughData() {
        val i = Progress.insights(listOf(d("2026-11-26", 4000), d("2026-11-27", 100)), "2026-11-27")
        assertEquals(4000L, i.lastWeekAverage)
        assertNull(i.weekBeforeAverage)
        assertNull(i.topWeekday)
        assertEquals(2, i.recordedDays30)
    }

    @Test fun monthGridPadsTheFirstWeek() {
        val cells = Progress.monthCells(YearMonth.of(2026, 11), DayOfWeek.MONDAY) // 1 Nov is a Sunday
        assertEquals(6, cells.indexOf("2026-11-01"))
        assertEquals(36, cells.size)
    }

    @Test fun backupRoundTrips() {
        val days = listOf(d("2026-11-25", 1234), d("2026-11-26", 0))
        val gaps = listOf(DataGap(1_000, 2_000, null, GapReason.REBOOT), DataGap(3_000, 4_000, 7, GapReason.SPANS_DAYS))
        val back = Backup.parse(Export.json(days, gaps, 0, "1.1.0"))
        assertEquals(days.map { it.dateKey to it.steps }, back.days.map { it.dateKey to it.steps })
        assertEquals(gaps, back.gaps)
    }

    @Test fun restorePlanNeverSumsOrOverwritesToday() {
        val file = Backup.Contents(
            listOf(d("2026-11-24", 10), d("2026-11-25", 20), d("2026-11-26", 30), d("2026-11-27", 40), d("2027-01-01", 5)),
            emptyList(),
        )
        val plan = Backup.plan(file, listOf(d("2026-11-25", 20), d("2026-11-26", 99), d("2026-11-27", 500)), "2026-11-27")
        assertEquals(listOf("2026-11-24"), plan.newDays.map { it.dateKey })
        assertEquals(listOf("2026-11-26"), plan.differing.map { it.dateKey })
        assertEquals(1, plan.identical)
        assertTrue(plan.keptToday)
    }

    @Test fun badBackupsAreRejected() {
        listOf(
            "", "hello", "[]", """{"schemaVersion":2,"days":[],"gaps":[]}""",
            """{"schemaVersion":1,"days":[{"date":"x"}],"gaps":[]}""",
            Export.json(listOf(d("2026-11-26", -5)), emptyList(), 0, "1"),
            "[".repeat(100),
        ).forEach { assertTrue(it, runCatching { Backup.parse(it) }.isFailure) }
    }
}
