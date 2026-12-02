package com.trackflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.trackflow.app.di.AppContainer

@Suppress("UNCHECKED_CAST")
class TrackFlowViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(DashboardViewModel::class.java) -> DashboardViewModel(container) as T
        modelClass.isAssignableFrom(HistoryViewModel::class.java) -> HistoryViewModel(container) as T
        modelClass.isAssignableFrom(ProviderViewModel::class.java) -> ProviderViewModel(container) as T
        modelClass.isAssignableFrom(GitHubViewModel::class.java) -> GitHubViewModel(container) as T
        modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(container) as T
        else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
