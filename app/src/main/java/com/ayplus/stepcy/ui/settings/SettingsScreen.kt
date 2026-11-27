package com.ayplus.stepcy.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayplus.stepcy.BuildConfig
import com.ayplus.stepcy.domain.model.ThemeChoice
import com.ayplus.stepcy.domain.model.UserSettings
import com.ayplus.stepcy.ui.components.Muted
import com.ayplus.stepcy.ui.components.Panel
import com.ayplus.stepcy.ui.components.ScreenTitle
import com.ayplus.stepcy.ui.components.SectionTitle
import com.ayplus.stepcy.ui.components.Stepper

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.settings.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val s = state ?: return
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.readBackup(context.contentResolver, uri)
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) viewModel.export(context.contentResolver, uri, asJson = false)
    }
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(context.contentResolver, uri, asJson = true)
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("Settings")
        Panel {
            SectionTitle("Goal and estimates")
            Stepper(
                "Daily step goal",
                "%,d".format(s.dailyGoal),
                { viewModel.setGoal(s.dailyGoal - 500) },
                { viewModel.setGoal(s.dailyGoal + 500) },
            )
            Stepper(
                "Stride length",
                "${s.strideCm} cm",
                { viewModel.setStride(s.strideCm - 1) },
                { viewModel.setStride(s.strideCm + 1) },
            )
            Muted("Distance is steps × stride, not GPS. A new stride applies to new steps only.")
            ToggleRow("Show miles", s.useMiles, viewModel::setUseMiles)
            ToggleRow("Show calorie estimate", s.showCalories, viewModel::setShowCalories)
            if (s.showCalories) {
                WeightField(s.weightKg, viewModel::setWeight)
                Muted("A rough walking estimate from distance and weight. Not medical information.")
            }
        }
        Panel {
            SectionTitle("Appearance")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChoice.entries.forEach { choice ->
                    FilterChip(
                        selected = s.theme == choice,
                        onClick = { viewModel.setTheme(choice) },
                        label = { Text(choice.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }
        Panel {
            SectionTitle("Background tracking")
            Muted(
                "Tracking runs with a visible notification. Force stop or strict battery saving on some phones " +
                    "can still stop it. Setting StepCy to unrestricted battery use helps.",
            )
            OutlinedButton({
                runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }) { Text("Battery settings") }
        }
        Panel {
            SectionTitle("Privacy and data")
            Muted(
                "StepCy keeps daily totals, estimates, gaps and your settings in its private storage on this phone. " +
                    "It uses physical activity access and notifications. No location, account, ads or analytics. " +
                    "Exported files go only where you save them.",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ csv.launch("stepcy-history.csv") }) { Text("Export CSV") }
                OutlinedButton({ json.launch("stepcy-history.json") }) { Text("Export JSON") }
            }
            OutlinedButton({ restore.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) {
                Text("Restore from JSON")
            }
            message?.let { Muted(it) }
            TextButton({ confirmDelete = true }) { Text("Delete all data") }
        }
        Muted("AY+ StepCy ${BuildConfig.VERSION_NAME}")
    }

    pending?.let { (_, plan) ->
        AlertDialog(
            onDismissRequest = viewModel::cancelRestore,
            title = { Text("Restore backup?") },
            text = {
                Text(
                    "${plan.newDays.size} new days, ${plan.differing.size} days that differ from this phone, " +
                        "${plan.identical} already the same." +
                        (if (plan.keptToday) " Today stays as it is." else "") +
                        " Totals are never added together.",
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton({ viewModel.restore(replaceDiffering = false) }) { Text("Add missing days only") }
                    if (plan.differing.isNotEmpty()) {
                        TextButton({ viewModel.restore(replaceDiffering = true) }) { Text("Also replace differing days") }
                    }
                }
            },
            dismissButton = { TextButton(viewModel::cancelRestore) { Text("Cancel") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete all data?") },
            text = {
                Text(
                    "This erases step history, gaps and settings, and turns tracking off. " +
                        "Files you already exported are not touched.",
                )
            },
            confirmButton = {
                TextButton({
                    confirmDelete = false
                    viewModel.deleteAll()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Keep") } },
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
private fun WeightField(weight: Int?, onChange: (Int?) -> Unit) {
    var text by rememberSaveable { mutableStateOf(weight?.toString() ?: "") }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            text = input.filter(Char::isDigit).take(3)
            val value = text.toIntOrNull()
            // Anything out of range removes the stored weight, so no stale estimate is shown.
            onChange(value?.takeIf { it in UserSettings.WEIGHT_RANGE })
        },
        label = { Text("Weight in kg (optional)") },
        supportingText = { Text("Between ${UserSettings.WEIGHT_RANGE.first} and ${UserSettings.WEIGHT_RANGE.last}. Clear to delete.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}
