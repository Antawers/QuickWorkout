package com.boycovd.quickworkout.di

import android.content.Context
import com.boycovd.quickworkout.core.domain.AndroidMonotonicClock
import com.boycovd.quickworkout.core.domain.AppClock
import com.boycovd.quickworkout.core.domain.MonotonicClock
import com.boycovd.quickworkout.core.domain.SystemClock
import com.boycovd.quickworkout.core.domain.UndoManager
import com.boycovd.quickworkout.core.domain.VoiceCommandCoordinator
import com.boycovd.quickworkout.core.domain.repository.BackupRepository
import com.boycovd.quickworkout.core.domain.repository.SettingsRepository
import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.domain.repository.WeightRepository
import com.boycovd.quickworkout.core.domain.usecase.AddEntryUseCase
import com.boycovd.quickworkout.core.domain.usecase.ObserveDashboardUseCase
import com.boycovd.quickworkout.core.domain.usecase.ObserveStatsUseCase
import com.boycovd.quickworkout.core.domain.usecase.QuickAddUseCase
import com.boycovd.quickworkout.core.domain.usecase.SeedUseCase
import com.boycovd.quickworkout.data.db.AppDatabase
import com.boycovd.quickworkout.data.repository.BackupRepositoryImpl
import com.boycovd.quickworkout.data.repository.SettingsRepositoryImpl
import com.boycovd.quickworkout.data.repository.TrackerRepositoryImpl
import com.boycovd.quickworkout.data.repository.WeightRepositoryImpl
import com.boycovd.quickworkout.core.model.VoiceFeedback
import kotlinx.coroutines.flow.MutableSharedFlow

/** Manual DI: constructor injection, no generated code and no framework at startup. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val clock: AppClock = SystemClock()
    val monotonicClock: MonotonicClock = AndroidMonotonicClock()
    val database by lazy { AppDatabase.get(appContext) }
    val trackerRepository: TrackerRepository by lazy { TrackerRepositoryImpl(database, clock) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepositoryImpl(appContext) }
    val weightRepository: WeightRepository by lazy { WeightRepositoryImpl(database) }
    val backupRepository: BackupRepository by lazy {
        BackupRepositoryImpl(appContext, trackerRepository, settingsRepository, weightRepository)
    }
    val undoManager by lazy { UndoManager(trackerRepository) }

    val addEntryUseCase by lazy { AddEntryUseCase(trackerRepository, clock, undoManager) }
    val quickAddUseCase by lazy { QuickAddUseCase(trackerRepository, addEntryUseCase) }
    val observeDashboardUseCase by lazy { ObserveDashboardUseCase(trackerRepository, clock) }
    val observeStatsUseCase by lazy { ObserveStatsUseCase(trackerRepository, clock) }
    val seedUseCase by lazy { SeedUseCase(trackerRepository) }

    val voiceFeedback = MutableSharedFlow<VoiceFeedback>(extraBufferCapacity = 8)
    val voiceCoordinator by lazy {
        VoiceCommandCoordinator(settingsRepository, trackerRepository, addEntryUseCase, voiceFeedback)
    }
}
