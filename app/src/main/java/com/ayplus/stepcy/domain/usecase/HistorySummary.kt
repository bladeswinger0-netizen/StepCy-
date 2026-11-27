package com.ayplus.stepcy.domain.usecase

import com.ayplus.stepcy.core.time.DatePolicy
import com.ayplus.stepcy.domain.model.DayRecord

data class DayCell(val dateKey: String, val record: DayRecord?)

data class HistorySummary(
    /** Oldest first, one cell per calendar day, ending today. */
    val cells: List<DayCell>,
    val recordedDays: Int,
    val totalSteps: Long,
    /** Over recorded days before today (today is still in progress). */
    val averageSteps: Long?,
    val bestDay: DayRecord?,
    val goalDays: Int,
) {
    companion object {
        fun build(records: List<DayRecord>, today: String, rangeDays: Int): HistorySummary {
            val byDate = records.associateBy { it.dateKey }
            val cells = (rangeDays - 1 downTo 0).map {
                val key = DatePolicy.daysBefore(today, it)
                DayCell(key, byDate[key])
            }
            val recorded = cells.mapNotNull { it.record }
            val finished = recorded.filter { it.dateKey != today }
            return HistorySummary(
                cells = cells,
                recordedDays = recorded.size,
                totalSteps = recorded.sumOf { it.steps },
                averageSteps = if (finished.isEmpty()) null else finished.sumOf { it.steps } / finished.size,
                bestDay = recorded.filter { it.steps > 0 }.maxByOrNull { it.steps },
                goalDays = recorded.count { it.steps >= it.goalSteps },
            )
        }
    }
}
