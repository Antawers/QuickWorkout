package presentation

data class WorkoutExercise(
    val name: String,
    val todaySum: Int,
    val yearlyGoal: Int?,
    val yearlyProgress: Int
)