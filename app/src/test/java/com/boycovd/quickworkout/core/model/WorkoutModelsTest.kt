package com.boycovd.quickworkout.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutModelsTest {
    @Test
    fun regularExerciseHasNoVisibleEquipmentLabel() {
        assertNull(Equipment.NONE.describe(null))
        assertNull(Equipment.NONE.describe(16.0))
    }

    @Test
    fun weightedExerciseShowsEquipmentAndFormattedWeight() {
        assertEquals("Гиря · 16 кг", Equipment.KETTLEBELL.describe(16.0))
        assertEquals("Гантели · 12,5 кг", Equipment.DUMBBELLS.describe(12.5))
        assertEquals("Штанга", Equipment.BARBELL.describe(null))
    }

    @Test
    fun planEntryDerivesPrescriptionAndTimedMode() {
        val reps = WorkoutPlanEntry(
            plan = WorkoutPlanItem(itemId = 1L, sets = 4, target = 12),
            item = TrackerItem(id = 1L, name = "Махи гирей", equipment = Equipment.KETTLEBELL, defaultWeightKg = 16.0),
        )
        assertEquals("4 × 12 раз", reps.prescription)
        assertEquals(false, reps.isTimed)
        assertEquals("Гиря · 16 кг", reps.equipmentLabel)

        val timed = WorkoutPlanEntry(
            plan = WorkoutPlanItem(itemId = 2L, sets = 3, target = 45),
            item = TrackerItem(id = 2L, name = "Планка", measurement = MeasurementType.SECONDS),
        )
        assertEquals("3 × 45 сек", timed.prescription)
        assertEquals(true, timed.isTimed)
        assertNull(timed.equipmentLabel)
    }

    @Test
    fun secondsHasOwnUnitAndQuickAdd() {
        assertEquals("сек", MeasurementType.SECONDS.defaultUnit)
        assertEquals(30, MeasurementType.SECONDS.defaultQuickAdd())
    }
}
