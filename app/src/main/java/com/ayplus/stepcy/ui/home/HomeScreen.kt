package com.ayplus.stepcy.ui.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayplus.stepcy.domain.model.GapReason
import com.ayplus.stepcy.domain.usecase.Estimates
import com.ayplus.stepcy.domain.usecase.TrackingStatus
import com.ayplus.stepcy.ui.components.Muted
import com.ayplus.stepcy.ui.components.Panel
import com.ayplus.stepcy.ui.components.ScreenTitle
import com.ayplus.stepcy.ui.components.SectionTitle
import com.ayplus.stepcy.ui.components.Stat
import com.ayplus.stepcy.ui.components.StepBars
import com.ayplus.stepcy.ui.components.TrackProgress
import com.ayplus.stepcy.ui.components.formatDay
import com.ayplus.stepcy.ui.components.formatMoment
import com.ayplus.stepcy.core.permissions.Permissions

@Composable
fun HomeScreen(viewModel: HomeViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshPermission()
        onPauseOrDispose { }
    }
    val ui = state ?: return
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            ScreenTitle("Today")
            Muted(formatDay(ui.todayKey, "EEEE, d MMMM"))
        }
        StatusPanel(ui.status, viewModel)
        // Without a sensor there is no honest number to show, not even zero.
        if (ui.status != TrackingStatus.NO_SENSOR) {
            TodayProgress(ui)
            TodayStats(ui)
        }
        ui.gapToday?.let { gap ->
            Panel {
                SectionTitle("Some activity is unassigned")
                Muted(
                    when (gap.reason) {
                        GapReason.SPANS_DAYS ->
                            "%,d steps between %s and %s span more than one day, so they aren't added to any day."
                                .format(gap.steps ?: 0, formatMoment(gap.fromWallMs), formatMoment(gap.toWallMs))
                        else ->
                            "The sensor restarted. Steps between %s and %s may be missing."
                                .format(formatMoment(gap.fromWallMs), formatMoment(gap.toWallMs))
                    },
                )
            }
        }
        Panel {
            SectionTitle("Last 7 days")
            StepBars(
                ui.week,
                ui.settings.dailyGoal,
                description = ui.week.joinToString { cell ->
                    formatDay(cell.dateKey) + ": " + (cell.record?.let { "${it.steps} steps" } ?: "no data")
                },
                modifier = Modifier.fillMaxWidth().height(120.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                ui.week.forEach { Muted(formatDay(it.dateKey, "EEEEE")) }
            }
        }
        ui.lastReadingAt?.let { Muted("Last sensor update ${formatMoment(it)}") }
        if (ui.status == TrackingStatus.TRACKING || ui.status == TrackingStatus.WAITING) {
            TextButton(viewModel::pauseTracking, Modifier.align(Alignment.CenterHorizontally)) {
                Text("Pause tracking")
            }
        }
    }
}

@Composable
private fun TodayProgress(ui: HomeUiState) {
    val goal = ui.settings.dailyGoal
    val steps = ui.today?.steps
    val big = with(LocalDensity.current) { 54.dp.toSp() }
    TrackProgress(
        progress = Estimates.progress(steps ?: 0, goal),
        goalMet = (steps ?: 0) >= goal,
        description = if (steps == null) {
            "No data yet today. Goal $goal steps."
        } else {
            "$steps of $goal steps, ${Estimates.percent(steps, goal)} percent of goal"
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                steps?.let { "%,d".format(it) } ?: "—",
                style = TextStyle(fontSize = big, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Muted(if (steps == null) "no data yet" else "of %,d steps".format(goal))
        }
    }
}

@Composable
private fun TodayStats(ui: HomeUiState) {
    val day = ui.today ?: return
    val settings = ui.settings
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val remaining = Estimates.remaining(day.steps, settings.dailyGoal)
        Stat("To go", if (remaining == 0L) "Goal met" else "%,d".format(remaining), Modifier.weight(1f))
        Stat("Distance (est.)", Estimates.formatDistance(day.distanceMeters, settings.useMiles), Modifier.weight(1f))
    }
    val weight = settings.weightKg
    if (settings.showCalories && weight != null) {
        Stat("Energy (rough estimate)", "≈ ${Estimates.calories(day.distanceMeters, weight)} kcal")
    }
}

@Composable
private fun StatusPanel(status: TrackingStatus, viewModel: HomeViewModel) {
    if (status == TrackingStatus.TRACKING) return
    val context = LocalContext.current
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (Permissions.hasActivityRecognition(context)) viewModel.enableTracking()
    }
    Panel {
        SectionTitle(
            when (status) {
                TrackingStatus.NO_SENSOR -> "No step counter on this phone"
                TrackingStatus.NEEDS_PERMISSION -> "Activity access needed"
                TrackingStatus.PAUSED -> "Tracking is off"
                TrackingStatus.STOPPED -> "Tracking isn't running"
                TrackingStatus.SENSOR_ERROR -> "The step sensor didn't start"
                else -> "Waiting for the sensor"
            },
        )
        Muted(
            when (status) {
                TrackingStatus.NO_SENSOR -> "StepCy needs the hardware step counter and won't guess steps without it."
                TrackingStatus.NEEDS_PERMISSION -> "Allow physical activity access to count steps. Saved history is kept."
                TrackingStatus.PAUSED -> "Steps taken while it is off aren't counted."
                TrackingStatus.STOPPED -> "Android may have stopped it. Battery restrictions can cause this."
                TrackingStatus.SENSOR_ERROR -> "Try again, or restart the phone."
                else -> "Walk a few steps. Some phones report with a short delay."
            },
        )
        when (status) {
            TrackingStatus.NEEDS_PERMISSION -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ request.launch(Permissions.trackingRequest()) }) { Text("Allow") }
                OutlinedButton({
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        ),
                    )
                }) { Text("App settings") }
            }
            TrackingStatus.PAUSED -> Button({ request.launch(Permissions.trackingRequest()) }) { Text("Turn on tracking") }
            TrackingStatus.STOPPED, TrackingStatus.SENSOR_ERROR ->
                Button(viewModel::restartTracking) { Text("Try again") }
            else -> Unit
        }
    }
}
