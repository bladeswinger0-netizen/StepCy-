package com.ayplus.stepcy.di

import android.content.Context
import com.ayplus.stepcy.core.time.ClockProvider
import com.ayplus.stepcy.core.time.SystemClockProvider
import com.ayplus.stepcy.data.local.StepCyDatabase
import com.ayplus.stepcy.data.preferences.UserPreferences
import com.ayplus.stepcy.data.repository.StepRepository
import com.ayplus.stepcy.data.sensor.AndroidStepSensorGateway
import com.ayplus.stepcy.tracking.TrackingController

/** Small hand-written dependency container. */
class AppContainer(val context: Context) {
    val clock: ClockProvider = SystemClockProvider
    val preferences = UserPreferences(context)
    val repository = StepRepository(StepCyDatabase.create(context), clock)
    val sensor = AndroidStepSensorGateway(context)
    val tracking = TrackingController(context, preferences, repository, sensor)
}
