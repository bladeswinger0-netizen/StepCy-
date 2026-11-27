package com.ayplus.stepcy

import android.app.Application
import com.ayplus.stepcy.di.AppContainer

class StepCyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
