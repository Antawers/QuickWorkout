package data

import androidx.room.Entity
import androidx.room.PrimaryKey
import domain.WorkoutExercise

@Entity(tableName = "workout_history")
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val repetitions: Int,
    val weight: Double,
    val timestamp: Long
)

// Конвертируем из БД в доменную модель приложения
fun WorkoutEntity.toDomain() = WorkoutExercise(
    name = name,
    repetitions = repetitions,
    weight = weight
)

// Конвертируем из доменной модели в сущность БД для сохранения
fun WorkoutExercise.toEntity() = WorkoutEntity(
    id = 0, // Передаем 0, чтобы Room автоматически сгенерировал уникальный ID
    name = name,
    repetitions = repetitions,
    weight = weight,
    timestamp = System.currentTimeMillis() // Время сохранения проставляется автоматически
)