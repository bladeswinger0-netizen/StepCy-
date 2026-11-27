package com.ayplus.stepcy.data.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/** Only TYPE_STEP_COUNTER is used. There is no silent accelerometer fallback. */
class AndroidStepSensorGateway(context: Context) {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val counter: Sensor? = manager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    fun isAvailable(): Boolean = counter != null

    fun register(listener: SensorEventListener): Boolean {
        val sensor = counter ?: return false
        return manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL) == true
    }

    fun unregister(listener: SensorEventListener) {
        manager?.unregisterListener(listener)
    }
}
