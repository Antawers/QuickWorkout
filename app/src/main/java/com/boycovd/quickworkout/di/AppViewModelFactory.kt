package com.boycovd.quickworkout.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.boycovd.quickworkout.feature.dashboard.DashboardViewModel
import com.boycovd.quickworkout.feature.settings.SettingsViewModel
import com.boycovd.quickworkout.feature.stats.StatsViewModel
import com.boycovd.quickworkout.feature.weight.WeightViewModel
import com.boycovd.quickworkout.feature.workout.WorkoutViewModel

class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(DashboardViewModel::class.java) -> DashboardViewModel(container) as T
        modelClass.isAssignableFrom(StatsViewModel::class.java) -> StatsViewModel(container) as T
        modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(container) as T
        modelClass.isAssignableFrom(WeightViewModel::class.java) -> WeightViewModel(container) as T
        modelClass.isAssignableFrom(WorkoutViewModel::class.java) -> WorkoutViewModel(container) as T
        else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
