package presentation

import domain.WorkoutExercise

data class WorkoutState(
    val exercises: List<WorkoutExercise> = emptyList(),

    // Управление шторкой
    val showBottomSheet: Boolean = false,
    val selectedExercise: WorkoutExercise? = null,

    // Поля ввода внутри шторки
    val currentRepetitions: String = "",
    val currentWeight: String = ""
)