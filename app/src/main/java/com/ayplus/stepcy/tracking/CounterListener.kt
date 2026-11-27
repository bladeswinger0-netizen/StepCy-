package com.ayplus.stepcy.tracking

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.os.SystemClock
import com.ayplus.stepcy.domain.model.CounterReading

/** Validates events and hands them off. No database work happens here. */
class CounterListener(
    private val bootId: Int,
    private val sessionId: String,
    private val onReading: (CounterReading) -> Unit,
) : SensorEventListener {
    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        val value = event.values.firstOrNull() ?: return
        if (!value.isFinite() || value < 0f) return
        onReading(
            CounterReading(
                raw = value.toLong(),
                eventElapsedNanos = event.timestamp,
                nowElapsedNanos = SystemClock.elapsedRealtimeNanos(),
                nowWallMs = System.currentTimeMillis(),
                bootId = bootId,
                sessionId = sessionId,
            ),
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
