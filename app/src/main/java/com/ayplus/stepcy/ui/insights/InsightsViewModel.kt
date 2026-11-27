package com.ayplus.stepcy.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayplus.stepcy.core.time.todayKeys
import com.ayplus.stepcy.di.AppContainer
import com.ayplus.stepcy.domain.usecase.Insights
import com.ayplus.stepcy.domain.usecase.Milestone
import com.ayplus.stepcy.domain.usecase.Progress
import com.ayplus.stepcy.domain.usecase.Streaks
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class InsightsUiState(val streaks: Streaks, val insights: Insights, val milestones: List<Milestone>)

class InsightsViewModel(container: AppContainer) : ViewModel() {
    val state: StateFlow<InsightsUiState?> =
        combine(todayKeys(container.clock), container.repository.observeAll()) { today, days ->
            InsightsUiState(
                Progress.streaks(days, today),
                Progress.insights(days, today),
                Progress.milestones(days),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
