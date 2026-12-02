package com.trackflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackflow.app.data.prefs.AppSettings
import com.trackflow.app.data.repository.TrackEventEntityView
import com.trackflow.app.di.AppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryUiState(
    val query: String = "",
    val tracks: List<TrackEventEntityView> = emptyList(),
    val totalCount: Int = 0,
    val pendingCount: Int = 0,
    val historyLimit: Int = AppSettings.DEFAULT_HISTORY_LIMIT,
)

class HistoryViewModel(private val container: AppContainer) : ViewModel() {

    private val query = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    private val results = combine(
        query,
        container.settings.historyLimitFlow,
    ) { text, limit -> text to limit }
        .flatMapLatest { (text, limit) ->
            if (text.isBlank()) {
                container.historyRepository.recent(limit)
            } else {
                container.historyRepository.search(text)
            }
        }

    val state = combine(
        query,
        results,
        container.database.trackEventDao().observeTotalCount(),
        container.database.trackEventDao().observePendingCount(),
        container.settings.historyLimitFlow,
    ) { search, tracks, total, pending, limit ->
        HistoryUiState(
            query = search,
            tracks = tracks,
            totalCount = total,
            pendingCount = pending,
            historyLimit = limit,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun clearHistory() {
        viewModelScope.launch {
            container.historyRepository.clearHistory()
            container.syncScheduler.requestManualSync()
        }
    }

    fun updateLimit(limit: Int) {
        viewModelScope.launch { container.historyRepository.updateHistoryLimit(limit) }
    }
}
