package com.ayplus.stepcy.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayplus.stepcy.ui.components.Muted
import com.ayplus.stepcy.ui.components.Panel
import com.ayplus.stepcy.ui.components.ScreenTitle
import com.ayplus.stepcy.ui.components.SectionTitle
import com.ayplus.stepcy.ui.components.Stat
import com.ayplus.stepcy.ui.components.formatDay
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun InsightsScreen(viewModel: InsightsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ui = state ?: return
    val i = ui.insights
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("Insights")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Current streak", days(ui.streaks.current), Modifier.weight(1f))
            Stat("Longest streak", days(ui.streaks.longest), Modifier.weight(1f))
        }
        Muted("A streak is days in a row that reached that day's goal. Today counts once you reach it.")
        Panel {
            SectionTitle("Daily average")
            Text("Last 7 full days: " + (i.lastWeekAverage?.let { "%,d".format(it) } ?: "not enough data"))
            Text("7 days before: " + (i.weekBeforeAverage?.let { "%,d".format(it) } ?: "not enough data"))
            Muted("Only days with recorded data are averaged.")
        }
        Panel {
            SectionTitle("Last 30 days")
            Text("Goal reached on ${i.goalDays30} of ${i.recordedDays30} recorded days.")
            val weekday = i.topWeekday
            Muted(
                if (weekday == null) {
                    "Your most active weekday appears after 14 recorded days."
                } else {
                    "Most active weekday overall: " + weekday.getDisplayName(TextStyle.FULL, Locale.getDefault())
                },
            )
        }
        Panel {
            SectionTitle("Milestones")
            ui.milestones.forEach { milestone ->
                val date = milestone.reachedOn
                Column(Modifier.fillMaxWidth()) {
                    Text(milestone.title)
                    Muted(if (date == null) "Not yet" else "Reached " + formatDay(date, "d MMM yyyy"))
                }
            }
        }
    }
}

private fun days(count: Int) = if (count == 1) "1 day" else "$count days"
