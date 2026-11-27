package com.ayplus.stepcy.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ayplus.stepcy.domain.model.ThemeChoice
import com.ayplus.stepcy.domain.model.UserSettings
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class UserPreferences(context: Context) {
    private val store = context.applicationContext.settingsStore

    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val tracking = booleanPreferencesKey("tracking_enabled")
        val goal = intPreferencesKey("daily_goal")
        val stride = intPreferencesKey("stride_cm")
        val miles = booleanPreferencesKey("use_miles")
        val calories = booleanPreferencesKey("show_calories")
        val weight = intPreferencesKey("weight_kg")
        val theme = stringPreferencesKey("theme")
    }

    val settings: Flow<UserSettings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { p ->
            UserSettings(
                onboarded = p[Keys.onboarded] ?: false,
                trackingEnabled = p[Keys.tracking] ?: false,
                dailyGoal = p[Keys.goal] ?: UserSettings.DEFAULT_GOAL,
                strideCm = p[Keys.stride] ?: UserSettings.DEFAULT_STRIDE_CM,
                useMiles = p[Keys.miles] ?: false,
                showCalories = p[Keys.calories] ?: false,
                weightKg = p[Keys.weight],
                theme = ThemeChoice.entries.firstOrNull { it.name == p[Keys.theme] } ?: ThemeChoice.SYSTEM,
            )
        }

    suspend fun current(): UserSettings = settings.first()

    suspend fun setOnboarded() { store.edit { it[Keys.onboarded] = true } }
    suspend fun setTrackingEnabled(value: Boolean) { store.edit { it[Keys.tracking] = value } }
    suspend fun setGoal(value: Int) { store.edit { it[Keys.goal] = value.coerceIn(UserSettings.GOAL_RANGE) } }
    suspend fun setStride(value: Int) { store.edit { it[Keys.stride] = value.coerceIn(UserSettings.STRIDE_RANGE) } }
    suspend fun setUseMiles(value: Boolean) { store.edit { it[Keys.miles] = value } }
    suspend fun setShowCalories(value: Boolean) { store.edit { it[Keys.calories] = value } }
    suspend fun setTheme(value: ThemeChoice) { store.edit { it[Keys.theme] = value.name } }

    suspend fun setWeight(value: Int?) {
        store.edit {
            if (value == null) it.remove(Keys.weight) else it[Keys.weight] = value.coerceIn(UserSettings.WEIGHT_RANGE)
        }
    }

    suspend fun clear() { store.edit { it.clear() } }
}
