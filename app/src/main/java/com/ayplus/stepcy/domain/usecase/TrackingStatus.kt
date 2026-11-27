package com.ayplus.stepcy.domain.usecase

/** What the app can truthfully say about tracking right now. */
enum class TrackingStatus {
    NO_SENSOR, NEEDS_PERMISSION, PAUSED, STOPPED, SENSOR_ERROR, WAITING, TRACKING;

    companion object {
        fun resolve(
            hasSensor: Boolean,
            hasPermission: Boolean,
            enabled: Boolean,
            serviceRunning: Boolean,
            registrationFailed: Boolean,
            hasReading: Boolean,
        ): TrackingStatus = when {
            !hasSensor -> NO_SENSOR
            !hasPermission -> NEEDS_PERMISSION
            !enabled -> PAUSED
            registrationFailed -> SENSOR_ERROR
            !serviceRunning -> STOPPED
            !hasReading -> WAITING
            else -> TRACKING
        }
    }
}
