package com.ayplus.stepcy.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayplus.stepcy.core.time.DatePolicy
import com.ayplus.stepcy.core.time.todayKeys
import com.ayplus.stepcy.di.AppContainer
import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.model.DayRecord
import com.ayplus.stepcy.domain.model.UserSettings
import com.ayplus.stepcy.domain.usecase.DayCell
import com.ayplus.stepcy.domain.usecase.HistorySummary
import com.ayplus.stepcy.domain.usecase.TrackingStatus
import com.ayplus.stepcy.tracking.TrackingState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val status: TrackingStatus,
    val todayKey: String,
    val today: DayRecord?,
    val week: List<DayCell>,
    val settings: UserSettings,
    val lastReadingAt: Long?,
    val gapToday: DataGap?,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val permission = MutableStateFlow(container.tracking.hasPermission())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activity = todayKeys(container.clock).flatMapLatest { today ->
        combine(
            container.repository.observeSince(DatePolicy.daysBefore(today, 6)),
            container.repository.observeGaps(5),
        ) { days, gaps -> Triple(today, days, gaps) }
    }

    val state: StateFlow<HomeUiState?> = combine(
        activity,
        container.preferences.settings,
        TrackingState.state,
        permission,
        container.repository.observeLastReadingAt(),
    ) { (today, days, gaps), settings, service, granted, lastAt ->
        HomeUiState(
            status = TrackingStatus.resolve(
                hasSensor = container.tracking.hasSensor(),
                hasPermission = granted,
                enabled = settings.trackingEnabled,
                serviceRunning = service.running,
                registrationFailed = service.registrationFailed,
                hasReading = service.hasReading,
            ),
            todayKey = today,
            today = days.firstOrNull { it.dateKey == today },
            week = HistorySummary.build(days, today, 7).cells,
            settings = settings,
            lastReadingAt = lastAt,
            gapToday = gaps.firstOrNull { DatePolicy.dateKey(it.toWallMs, container.clock.zone()) == today },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun refreshPermission() {
        permission.value = container.tracking.hasPermission()
    }

    fun enableTracking() {
        refreshPermission()
        viewModelScope.launch { container.tracking.enable() }
    }

    fun pauseTracking() {
        viewModelScope.launch { container.tracking.disable() }
    }

    fun restartTracking() {
        viewModelScope.launch { container.tracking.ensureRunning() }
    }
}
