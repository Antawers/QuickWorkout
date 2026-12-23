package com.boycovd.quickworkout.data.repository

import com.boycovd.quickworkout.core.domain.repository.WeightRepository
import com.boycovd.quickworkout.core.model.WeightEntry
import com.boycovd.quickworkout.data.db.AppDatabase
import com.boycovd.quickworkout.data.db.Mappers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WeightRepositoryImpl(database: AppDatabase) : WeightRepository {
    private val dao = database.weightDao()

    override fun observeEntries(): Flow<List<WeightEntry>> =
        dao.observeAll().map { list -> list.map(Mappers::weight) }

    override suspend fun save(entry: WeightEntry) {
        dao.deleteOtherForDay(entry.epochDay, entry.id)
        dao.upsert(Mappers.weightEntity(entry))
    }

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun all(): List<WeightEntry> = dao.all().map(Mappers::weight)

    /** Merge by day: imported values overwrite the same day, other days stay untouched. */
    override suspend fun importEntries(entries: List<WeightEntry>) {
        entries.forEach { save(it) }
    }

    override suspend fun replaceAll(entries: List<WeightEntry>) {
        dao.clear()
        dao.insertAll(entries.map(Mappers::weightEntity))
    }
}
