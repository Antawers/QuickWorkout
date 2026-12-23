package com.boycovd.quickworkout.core.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.ZoneId

/** Small abstraction so date-dependent logic can be tested deterministically. */
interface AppClock {
    fun today(): LocalDate
    fun nowMillis(): Long
    fun observeToday(): Flow<LocalDate>
}

class SystemClock(
    private val zone: ZoneId = ZoneId.systemDefault(),
) : AppClock {
    override fun today(): LocalDate = LocalDate.now(zone)
    override fun nowMillis(): Long = System.currentTimeMillis()

    override fun observeToday(): Flow<LocalDate> = flow {
        while (true) {
            val current = today()
            emit(current)
            val nextMidnight = current.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            delay((nextMidnight - nowMillis()).coerceAtLeast(1_000L))
        }
    }.distinctUntilChanged()
}

class FixedClock(
    private val fixedDate: LocalDate,
    private val fixedMillis: Long = fixedDate.toEpochDay() * 86_400_000L,
) : AppClock {
    override fun today(): LocalDate = fixedDate
    override fun nowMillis(): Long = fixedMillis
    override fun observeToday(): Flow<LocalDate> = kotlinx.coroutines.flow.flowOf(fixedDate)
}
