package com.ayplus.stepcy.tracking

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import androidx.core.app.ServiceCompat
import com.ayplus.stepcy.StepCyApp
import com.ayplus.stepcy.core.permissions.Permissions
import com.ayplus.stepcy.core.time.todayKeys
import com.ayplus.stepcy.domain.model.CounterReading
import com.ayplus.stepcy.widget.StepWidget
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * User-visible foreground service (type "health") that keeps the step counter
 * registered. It owns the sensor lifecycle only; counting rules live in
 * [CounterReconciler].
 */
class StepTrackingService : Service() {
    private val container get() = (application as StepCyApp).container
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Bounded: counter values are cumulative, so dropping the oldest loses no steps.
    private val readings = Channel<CounterReading>(128, BufferOverflow.DROP_OLDEST)
    private var listener: CounterListener? = null
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE) {
            pause()
            return START_NOT_STICKY
        }
        if (!enterForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!started) {
            started = true
            startTracking()
        }
        return START_STICKY
    }

    private fun enterForeground(): Boolean {
        if (!Permissions.hasActivityRecognition(this)) return false
        return try {
            TrackingNotification.createChannel(this)
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            } else {
                0
            }
            ServiceCompat.startForeground(
                this, TrackingNotification.ID, TrackingNotification.build(this, null, 0), type,
            )
            true
        } catch (e: Exception) {
            Log.w(TAG, "Could not enter the foreground", e)
            false
        }
    }

    private fun startTracking() {
        scope.launch {
            if (!container.preferences.current().trackingEnabled) {
                stopSelf()
                return@launch
            }
            val bootId = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1)
            val newListener = CounterListener(bootId, UUID.randomUUID().toString()) { readings.trySend(it) }
            if (!container.sensor.register(newListener)) {
                TrackingState.state.value = ServiceState(running = false, registrationFailed = true)
                stopSelf()
                return@launch
            }
            listener = newListener
            TrackingState.state.value = ServiceState(running = true)
            consumeReadings()
            keepNotificationFresh()
        }
    }

    private fun consumeReadings() {
        scope.launch(Dispatchers.IO) {
            for (reading in readings) {
                try {
                    container.repository.record(reading, container.preferences.current()) {
                        container.preferences.current().trackingEnabled
                    }
                    TrackingState.state.update { it.copy(hasReading = true) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // The transaction rolled back, so the next reading recovers the delta.
                    Log.w(TAG, "Could not save a reading", e)
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun keepNotificationFresh() {
        scope.launch {
            val today = todayKeys(container.clock).flatMapLatest { container.repository.observeDay(it) }
            // null stays null: no row yet is not the same as zero steps.
            combine(today, container.preferences.settings) { day, s -> day?.steps to s.dailyGoal }
                .distinctUntilChanged()
                .conflate()
                .collect { (steps, goal) ->
                    getSystemService(NotificationManager::class.java).notify(
                        TrackingNotification.ID,
                        TrackingNotification.build(this@StepTrackingService, steps, goal),
                    )
                    StepWidget.render(this@StepTrackingService, steps, goal)
                    delay(3_000) // at most one update every few seconds
                }
        }
    }

    private fun pause() {
        unregister()
        scope.launch {
            container.preferences.setTrackingEnabled(false)
            ServiceCompat.stopForeground(this@StepTrackingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun unregister() {
        listener?.let { container.sensor.unregister(it) }
        listener = null
    }

    override fun onDestroy() {
        unregister()
        scope.cancel()
        TrackingState.state.update { ServiceState(registrationFailed = it.registrationFailed) }
        super.onDestroy()
    }

    companion object {
        const val ACTION_PAUSE = "com.ayplus.stepcy.PAUSE"
        private const val TAG = "StepTracking"
    }
}
