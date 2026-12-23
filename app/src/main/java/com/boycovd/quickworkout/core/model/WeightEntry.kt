package com.boycovd.quickworkout.core.model

/** One body-weight measurement per calendar day. */
data class WeightEntry(
    val id: Long = 0L,
    val epochDay: Int,
    val weightKg: Double,
    val recordedAt: Long = 0L,
)
