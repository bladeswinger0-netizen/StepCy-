package com.ayplus.stepcy.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayplus.stepcy.BuildConfig
import com.ayplus.stepcy.core.time.DatePolicy
import com.ayplus.stepcy.di.AppContainer
import com.ayplus.stepcy.domain.model.ThemeChoice
import com.ayplus.stepcy.domain.model.UserSettings
import com.ayplus.stepcy.domain.usecase.Backup
import com.ayplus.stepcy.domain.usecase.Export
import com.ayplus.stepcy.widget.StepWidget
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val preferences = container.preferences

    val settings: StateFlow<UserSettings?> =
        preferences.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val message = MutableStateFlow<String?>(null)

    fun setGoal(value: Int) = edit {
        val goal = value.coerceIn(UserSettings.GOAL_RANGE)
        preferences.setGoal(goal)
        container.repository.updateTodayGoal(goal)
    }

    fun setStride(value: Int) = edit { preferences.setStride(value) }
    fun setUseMiles(value: Boolean) = edit { preferences.setUseMiles(value) }
    fun setShowCalories(value: Boolean) = edit { preferences.setShowCalories(value) }
    fun setWeight(value: Int?) = edit { preferences.setWeight(value) }
    fun setTheme(value: ThemeChoice) = edit { preferences.setTheme(value) }

    fun export(resolver: ContentResolver, uri: Uri, asJson: Boolean) = edit {
        message.value = try {
            withContext(Dispatchers.IO) {
                val days = container.repository.allDays()
                val text = if (asJson) {
                    Export.json(days, container.repository.allGaps(), container.clock.nowWallMs(), BuildConfig.VERSION_NAME)
                } else {
                    Export.csv(days)
                }
                val stream = resolver.openOutputStream(uri, "wt") ?: error("Could not open the file")
                stream.use { it.write(text.toByteArray()) }
            }
            "Export saved."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Export failed: ${e.message ?: "Unknown error"}"
        }
    }

    /** A parsed backup waiting for the user to confirm. */
    val pending = MutableStateFlow<Pair<Backup.Contents, Backup.Plan>?>(null)

    fun readBackup(resolver: ContentResolver, uri: Uri) = edit {
        message.value = null
        try {
            pending.value = withContext(Dispatchers.IO) {
                val bytes = ByteArrayOutputStream()
                val input = resolver.openInputStream(uri) ?: error("Could not open the file")
                input.use {
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = it.read(buffer)
                        if (count < 0) break
                        bytes.write(buffer, 0, count)
                        require(bytes.size() <= Backup.MAX_BYTES) { "The file is too large." }
                    }
                }
                val contents = Backup.parse(bytes.toString("UTF-8"))
                contents to Backup.plan(contents, container.repository.allDays(), DatePolicy.today(container.clock))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message.value = "Nothing was restored: ${e.message ?: "Unknown error"}"
        }
    }

    fun restore(replaceDiffering: Boolean) = edit {
        val (contents, plan) = pending.value ?: return@edit
        pending.value = null
        message.value = try {
            container.repository.restore(plan, contents.gaps, replaceDiffering)
            "Backup restored."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Restore failed, nothing changed: ${e.message ?: "Unknown error"}"
        }
    }

    fun cancelRestore() {
        pending.value = null
    }

    fun deleteAll() = edit {
        message.value = null
        try {
            container.tracking.disable()
            container.repository.deleteAll()
            preferences.clear()
            StepWidget.render(container.context, null, UserSettings.DEFAULT_GOAL)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message.value = "Could not delete all data: ${e.message ?: "Unknown error"}"
        }
    }

    private fun edit(block: suspend CoroutineScope.() -> Unit) {
        viewModelScope.launch { block() }
    }
}
