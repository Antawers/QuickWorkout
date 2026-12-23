package com.boycovd.quickworkout.core.domain

import com.boycovd.quickworkout.core.domain.repository.SettingsRepository
import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.domain.usecase.AddEntryUseCase
import com.boycovd.quickworkout.core.domain.usecase.AddResult
import com.boycovd.quickworkout.core.model.VoiceFeedback
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first

/** Single entry point for full-voice phrases from the big button and from the hands-free service. */
class VoiceCommandCoordinator(
    private val settingsRepository: SettingsRepository,
    private val trackerRepository: TrackerRepository,
    private val addEntry: AddEntryUseCase,
    private val feedback: MutableSharedFlow<VoiceFeedback>,
) {
    val events: Flow<VoiceFeedback> get() = feedback

    suspend fun process(spoken: String): VoiceFeedback {
        val settings = settingsRepository.observe().first()
        val items = trackerRepository.observeItems(includeArchived = false).first()
        val parsed = VoiceInputParser.parse(
            spoken = spoken,
            items = items,
            trigger = settings.voiceTrigger,
        )
        val result = if (!parsed.ok) {
            VoiceFeedback(parsed.error ?: "Не распознано", isError = true)
        } else {
            val item = parsed.item!!
            val amount = parsed.amount!!
            when (addEntry(item, amount)) {
                is AddResult.Added -> VoiceFeedback("${item.name}: +$amount", canUndo = true)
                AddResult.Removed -> VoiceFeedback("${item.name}: снято")
                AddResult.Invalid -> VoiceFeedback("Число должно быть больше нуля", isError = true)
            }
        }
        feedback.emit(result)
        return result
    }
}
