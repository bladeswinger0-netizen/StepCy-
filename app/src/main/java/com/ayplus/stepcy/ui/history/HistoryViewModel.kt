package com.ayplus.stepcy.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayplus.stepcy.core.time.todayKeys
import com.ayplus.stepcy.di.AppContainer
import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.model.DayRecord
import com.ayplus.stepcy.domain.model.UserSettings
import com.ayplus.stepcy.domain.usecase.HistorySummary
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class HistoryUiState(
    val rangeDays: Int,
    val summary: HistorySummary,
    val byDate: Map<String, DayRecord>,
    val gaps: List<DataGap>,
    val settings: UserSettings,
    val selected: String,
    val calendar: Boolean,
    val month: YearMonth,
    val currentMonth: YearMonth,
)

private data class Choice(
    val range: Int = 7,
    val picked: String? = null,
    val calendar: Boolean = false,
    val month: YearMonth? = null,
)

class HistoryViewModel(container: AppContainer) : ViewModel() {
    private val choice = MutableStateFlow(Choice())

    val state: StateFlow<HistoryUiState?> = combine(
        todayKeys(container.clock),
        choice,
        container.repository.observeAll(),
        container.repository.observeGaps(),
        container.preferences.settings,
    ) { today, chosen, records, gaps, settings ->
        val current = YearMonth.from(LocalDate.parse(today))
        HistoryUiState(
            rangeDays = chosen.range,
            summary = HistorySummary.build(records, today, chosen.range),
            byDate = records.associateBy { it.dateKey },
            gaps = gaps,
            settings = settings,
            selected = chosen.picked ?: today,
            calendar = chosen.calendar,
            month = chosen.month ?: current,
            currentMonth = current,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // A changed range or view goes back to today, so the detail card never shows a hidden date.
    fun setRange(days: Int) = choice.update { it.copy(range = days, calendar = false, picked = null) }

    fun showCalendar() = choice.update { it.copy(calendar = true, picked = null, month = null) }

    fun showMonth(month: YearMonth) = choice.update { it.copy(month = month) }

    fun select(dateKey: String) = choice.update { it.copy(picked = dateKey) }
}
