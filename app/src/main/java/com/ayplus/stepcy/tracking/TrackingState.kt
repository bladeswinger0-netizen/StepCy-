package com.ayplus.stepcy.tracking

import kotlinx.coroutines.flow.MutableStateFlow

data class ServiceState(
    val running: Boolean = false,
    val registrationFailed: Boolean = false,
    val hasReading: Boolean = false,
)

/** In-process view of the service. A new process starts as "not running", which is true. */
object TrackingState {
    val state = MutableStateFlow(ServiceState())
}
