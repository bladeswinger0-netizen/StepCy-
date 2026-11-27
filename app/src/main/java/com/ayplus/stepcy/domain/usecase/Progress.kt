package com.ayplus.stepcy.domain.usecase

import com.ayplus.stepcy.domain.model.DayRecord
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

data class Streaks(val current: Int, val longest: Int)

data class Milestone(val title: String, val reachedOn: String?)

data class Insights(
    val lastWeekAverage: Long?,
    val weekBeforeAverage: Long?,
    val goalDays30: Int,
    val recordedDays30: Int,
    val topWeekday: DayOfWeek?,
)

/**
 * Everything here is derived from saved days, so nothing can drift out of sync.
 * Rules: days are calendar dates (daylight saving is irrelevant), each day is judged
 * by its own saved goal, a day with no data breaks a streak, and today does not
 * break one while it is still in progress.
 */
object Progress {
    private fun DayRecord.met() = steps >= goalSteps

    /** Pairs of date and streak length ending on that date. */
    private fun runs(days: List<DayRecord>): List<Pair<LocalDate, Int>> {
        var previous: LocalDate? = null
        var length = 0
        return days.filter { it.met() }.map { LocalDate.parse(it.dateKey) }.sorted().map { date ->
            length = if (previous?.plusDays(1) == date) length + 1 else 1
            previous = date
            date to length
        }
    }

    fun streaks(days: List<DayRecord>, today: String): Streaks {
        val runs = runs(days.filter { it.dateKey <= today })
        val end = LocalDate.parse(today)
        val last = runs.lastOrNull()
        val current = if (last != null && (last.first == end || last.first == end.minusDays(1))) last.second else 0
        return Streaks(current, runs.maxOfOrNull { it.second } ?: 0)
    }

    fun milestones(days: List<DayRecord>): List<Milestone> {
        val sorted = days.sortedBy { it.dateKey }
        val runs = runs(sorted)
        fun firstDay(test: (DayRecord) -> Boolean) = sorted.firstOrNull(test)?.dateKey
        fun streak(n: Int) = runs.firstOrNull { it.second >= n }?.first?.toString()
        fun total(target: Long): String? {
            var sum = 0L
            return sorted.firstOrNull { sum += it.steps; sum >= target }?.dateKey
        }
        return listOf(
            Milestone("First daily goal", firstDay { it.met() }),
            Milestone("5,000 steps in a day", firstDay { it.steps >= 5_000 }),
            Milestone("10,000 steps in a day", firstDay { it.steps >= 10_000 }),
            Milestone("20,000 steps in a day", firstDay { it.steps >= 20_000 }),
            Milestone("3 goal days in a row", streak(3)),
            Milestone("7 goal days in a row", streak(7)),
            Milestone("30 goal days in a row", streak(30)),
            Milestone("100,000 steps in total", total(100_000)),
            Milestone("500,000 steps in total", total(500_000)),
            Milestone("1,000,000 steps in total", total(1_000_000)),
        )
    }

    fun insights(days: List<DayRecord>, today: String): Insights {
        val end = LocalDate.parse(today)
        val dated = days.map { LocalDate.parse(it.dateKey) to it }.filter { !it.first.isAfter(end) }
        fun between(from: Long, to: Long) = dated
            .filter { !it.first.isBefore(end.minusDays(from)) && !it.first.isAfter(end.minusDays(to)) }
            .map { it.second }
        fun average(list: List<DayRecord>) = if (list.isEmpty()) null else list.sumOf { it.steps } / list.size
        val month = between(29, 0)
        val finished = dated.filter { it.first.isBefore(end) }
        // Two weeks of data before naming a weekday, to avoid reading noise as a habit.
        val top = if (finished.size < 14) null else finished
            .groupBy({ it.first.dayOfWeek }, { it.second.steps })
            .maxByOrNull { it.value.average() }?.key
        return Insights(
            lastWeekAverage = average(between(7, 1)),
            weekBeforeAverage = average(between(14, 8)),
            goalDays30 = month.count { it.met() },
            recordedDays30 = month.size,
            topWeekday = top,
        )
    }

    /** Date keys for a month grid, with nulls padding the first week. */
    fun monthCells(month: YearMonth, firstDayOfWeek: DayOfWeek): List<String?> {
        val lead = (month.atDay(1).dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        return List<String?>(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it).toString() }
    }
}
