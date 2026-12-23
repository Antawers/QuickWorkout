package com.boycovd.quickworkout.core.domain.usecase

import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.model.TrackerItem

/** First launch: two familiar exercises, no goals. The user can change or archive everything. */
class SeedUseCase(private val repository: TrackerRepository) {
    suspend operator fun invoke() {
        if (repository.countItems() > 0) return
        repository.add(
            TrackerItem(
                name = "Отжимания",
                quickAddAmount = 10,
                sortOrder = 0,
            ),
        )
        repository.add(
            TrackerItem(
                name = "Подтягивания",
                quickAddAmount = 5,
                sortOrder = 1,
            ),
        )
    }
}
