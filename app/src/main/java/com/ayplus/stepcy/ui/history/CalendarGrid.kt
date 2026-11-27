package com.ayplus.stepcy.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ayplus.stepcy.domain.model.DayRecord
import com.ayplus.stepcy.domain.usecase.Progress
import com.ayplus.stepcy.ui.components.Muted
import com.ayplus.stepcy.ui.components.Panel
import com.ayplus.stepcy.ui.components.formatDay
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

/** Filled = goal reached, ringed = recorded, plain = no data. */
@Composable
fun CalendarGrid(
    month: YearMonth,
    currentMonth: YearMonth,
    byDate: Map<String, DayRecord>,
    selected: String,
    onMonth: (YearMonth) -> Unit,
    onSelect: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val cells = Progress.monthCells(month, WeekFields.of(Locale.getDefault()).firstDayOfWeek)
    Panel {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                { onMonth(month.minusMonths(1)) },
                Modifier.semantics { contentDescription = "Previous month" },
            ) { Text("‹") }
            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")))
            TextButton(
                { onMonth(month.plusMonths(1)) },
                Modifier.semantics { contentDescription = "Next month" },
                enabled = month.isBefore(currentMonth),
            ) { Text("›") }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                for (column in 0 until 7) {
                    val key = week.getOrNull(column)
                    val record = key?.let { byDate[it] }
                    val met = record != null && record.steps >= record.goalSteps
                    var cell = Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                    if (key != null) {
                        cell = cell.background(if (met) colors.secondary else Color.Transparent, CircleShape)
                        if (key == selected) {
                            cell = cell.border(3.dp, colors.onSurface, CircleShape)
                        } else if (record != null && !met) {
                            cell = cell.border(1.dp, colors.primary, CircleShape)
                        }
                        val spoken = formatDay(key) + ": " +
                            (record?.let { "${it.steps} steps" + if (met) ", goal reached" else "" } ?: "no data")
                        cell = cell.clickable { onSelect(key) }.semantics { contentDescription = spoken }
                    }
                    Box(cell, contentAlignment = Alignment.Center) {
                        if (key != null) {
                            Text(
                                key.takeLast(2).toInt().toString(),
                                color = if (met) colors.onSecondary else colors.onSurface,
                            )
                        }
                    }
                }
            }
        }
        Muted("Filled: goal reached. Ringed: recorded. Plain: no data.")
    }
}
