package com.ayplus.stepcy.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ayplus.stepcy.core.permissions.Permissions
import com.ayplus.stepcy.di.AppContainer
import com.ayplus.stepcy.domain.model.UserSettings
import com.ayplus.stepcy.ui.components.Muted
import com.ayplus.stepcy.ui.components.ScreenTitle
import com.ayplus.stepcy.ui.components.Stepper
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(container: AppContainer) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var goal by rememberSaveable { mutableIntStateOf(UserSettings.DEFAULT_GOAL) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val hasSensor = container.tracking.hasSensor()

    fun finish(turnOn: Boolean) {
        scope.launch {
            container.preferences.setGoal(goal)
            if (turnOn) container.tracking.enable()
            // Last, because it removes this screen and its coroutine scope.
            container.preferences.setOnboarded()
        }
    }

    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        finish(Permissions.hasActivityRecognition(context))
    }

    BackHandler(enabled = page > 0) { page-- }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("AY+ StepCy", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        when (page) {
            0 -> {
                ScreenTitle("Your steps, counted honestly")
                Muted("Daily totals and history from your phone's step counter. Distance and calories are labelled as estimates.")
                Button({ page = 1 }, Modifier.fillMaxWidth()) { Text("Continue") }
            }
            1 -> {
                ScreenTitle(if (hasSensor) "Step counter found" else "No step counter found")
                Muted(
                    if (hasSensor) {
                        "This phone has the low-power hardware sensor StepCy uses."
                    } else {
                        "This phone can't count steps with StepCy. It won't invent numbers from other sensors."
                    },
                )
                Button({ page = 2 }, Modifier.fillMaxWidth()) { Text("Continue") }
            }
            2 -> {
                ScreenTitle("Pick a daily goal")
                Stepper(
                    "Daily step goal",
                    "%,d".format(goal),
                    { goal = (goal - 500).coerceIn(UserSettings.GOAL_RANGE) },
                    { goal = (goal + 500).coerceIn(UserSettings.GOAL_RANGE) },
                )
                Muted("You can change it any time.")
                Button({ if (hasSensor) page = 3 else finish(false) }, Modifier.fillMaxWidth()) { Text("Continue") }
            }
            else -> {
                ScreenTitle("Turn on tracking")
                Muted(
                    "StepCy asks for physical activity access to read the step counter, and notification access " +
                        "to show that tracking is running. It never asks for location.",
                )
                Button(
                    {
                        val wanted = Permissions.trackingRequest()
                        if (wanted.isEmpty()) finish(true) else request.launch(wanted)
                    },
                    Modifier.fillMaxWidth(),
                ) { Text("Turn on tracking") }
                TextButton({ finish(false) }, Modifier.fillMaxWidth()) { Text("Not now") }
            }
        }
    }
}
