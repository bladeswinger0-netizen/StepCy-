package com.ayplus.stepcy.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayplus.stepcy.domain.model.GapReason
import com.ayplus.stepcy.domain.model.UserSettings
import com.ayplus.stepcy.domain.usecase.DayCell
import com.ayplus.stepcy.domain.usecase.Estimates
import com.ayplus.stepcy.ui.components.Muted
import com.ayplus.stepcy.ui.components.Panel
import com.ayplus.stepcy.ui.components.ScreenTitle
import com.ayplus.stepcy.ui.components.SectionTitle
import com.ayplus.stepcy.ui.components.Stat
import com.ayplus.stepcy.ui.components.StepBars
import com.ayplus.stepcy.ui.components.formatDay
import com.ayplus.stepcy.ui.components.formatMoment

@Composable
fun HistoryScreen(viewModel: HistoryViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ui = state ?: return
    val summary = ui.summary
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("History") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 30, 90).forEach { days ->
                    FilterChip(
                        selected = !ui.calendar && ui.rangeDays == days,
                        onClick = { viewModel.setRange(days) },
                        label = { Text("$days days") },
                    )
                }
                FilterChip(selected = ui.calendar, onClick = { viewModel.showCalendar() }, label = { Text("Month") })
            }
        }
        if (ui.calendar) {
            item {
                CalendarGrid(
                    ui.month, ui.currentMonth, ui.byDate, ui.selected,
                    onMonth = { viewModel.showMonth(it) }, onSelect = { viewModel.select(it) },
                )
            }
            item { DayDetail(DayCell(ui.selected, ui.byDate[ui.selected]), ui.settings) }
        } else {
            item {
                Panel {
                    StepBars(
                        summary.cells,
                        ui.settings.dailyGoal,
                        description = "Daily steps for the last ${ui.rangeDays} days. " +
                            "${summary.recordedDays} days have data. The list below has every value.",
                        modifier = Modifier.fillMaxWidth().height(170.dp),
                        selected = ui.selected,
                        onSelect = { viewModel.select(it) },
                    )
                    Muted("○ no data   ▁ zero   ┄ current goal")
                }
            }
            summary.cells.firstOrNull { it.dateKey == ui.selected }?.let { cell ->
                item { DayDetail(cell, ui.settings) }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("Daily average", summary.averageSteps?.let { "%,d".format(it) } ?: "—", Modifier.weight(1f))
                    Stat("Goal days", "${summary.goalDays}/${summary.recordedDays}", Modifier.weight(1f))
                }
            }
            summary.bestDay?.let { best ->
                item { Stat("Best day", "%,d · %s".format(best.steps, formatDay(best.dateKey))) }
            }
            item { SectionTitle("Every day") }
            items(summary.cells.asReversed(), key = { it.dateKey }) { cell ->
                Row(
                    Modifier.fillMaxWidth().clickable { viewModel.select(cell.dateKey) }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatDay(cell.dateKey))
                    val record = cell.record
                    if (record == null) Muted("No data") else Text("%,d".format(record.steps))
                }
                HorizontalDivider()
            }
        }
        if (ui.gaps.isNotEmpty()) {
            item { SectionTitle("Gaps and unassigned activity") }
            items(ui.gaps) { gap ->
                val what = when (gap.reason) {
                    GapReason.SPANS_DAYS -> "%,d steps spanning more than one day".format(gap.steps ?: 0)
                    GapReason.REBOOT -> "Phone restarted, steps may be missing"
                    GapReason.COUNTER_RESET -> "Sensor reset, steps may be missing"
                }
                Panel {
                    Text(what)
                    Muted("${formatMoment(gap.fromWallMs)} → ${formatMoment(gap.toWallMs)}")
                }
            }
        }
    }
}

@Composable
private fun DayDetail(cell: DayCell, settings: UserSettings) {
    Panel {
        SectionTitle(formatDay(cell.dateKey, "EEEE, d MMMM"))
        val record = cell.record
        if (record == null) {
            Muted("No data was recorded. This is not the same as zero steps.")
        } else {
            Text("%,d steps of %,d".format(record.steps, record.goalSteps))
            Muted("About " + Estimates.formatDistance(record.distanceMeters, settings.useMiles) + " (estimate from stride length)")
            val weight = settings.weightKg
            if (settings.showCalories && weight != null) {
                Muted("≈ ${Estimates.calories(record.distanceMeters, weight)} kcal (rough estimate)")
            }
            Muted("Source: phone step counter")
        }
    }
}
