package com.ayplus.stepcy.tracking

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.ayplus.stepcy.core.permissions.Permissions
import com.ayplus.stepcy.data.preferences.UserPreferences
import com.ayplus.stepcy.data.repository.StepRepository
import com.ayplus.stepcy.data.sensor.AndroidStepSensorGateway
import kotlinx.coroutines.flow.update

class TrackingController(
    private val context: Context,
    private val preferences: UserPreferences,
    private val repository: StepRepository,
    private val sensor: AndroidStepSensorGateway,
) {
    fun hasSensor() = sensor.isAvailable()
    fun hasPermission() = Permissions.hasActivityRecognition(context)

    /** The user turned tracking on. Steps taken while it was off are not counted. */
    suspend fun enable() {
        if (!hasSensor() || !hasPermission()) return
        repository.resetBaseline()
        preferences.setTrackingEnabled(true)
        startService()
    }

    suspend fun disable() {
        preferences.setTrackingEnabled(false)
        context.stopService(serviceIntent())
        TrackingState.state.value = ServiceState()
    }

    /**
     * Restarts the service if the user wants tracking but it is not running
     * (process killed, reboot, update). The checkpoint is kept for reconciliation.
     */
    suspend fun ensureRunning() {
        if (!preferences.current().trackingEnabled || !hasSensor()) return
        if (!hasPermission()) {
            // Permission was revoked: do not count the unpermitted interval later.
            repository.resetBaseline()
            return
        }
        if (!TrackingState.state.value.running) startService()
    }

    private fun startService() {
        try {
            TrackingState.state.update { it.copy(registrationFailed = false) }
            ContextCompat.startForegroundService(context, serviceIntent())
        } catch (e: Exception) {
            // The OS can refuse background starts; the UI then shows "not running".
            Log.w("TrackingController", "Service start refused", e)
        }
    }

    private fun serviceIntent() = Intent(context, StepTrackingService::class.java)
}
