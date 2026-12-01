package com.boycovd.quickworkout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boycovd.quickworkout.data.WorkoutDao
import com.boycovd.quickworkout.data.toDomain
import com.boycovd.quickworkout.data.toEntity
import domain.WorkoutExercise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WorkoutViewModel(private val dao: WorkoutDao) : ViewModel() {

    // Будем хранить в состоянии список доменных моделей для отображения в UI
    private val _exercises = MutableStateFlow<List<WorkoutExercise>>(emptyList())
    val exercises: StateFlow<List<WorkoutExercise>> = _exercises.asStateFlow()

    init {
        // Загружаем данные из БД и сразу конвертируем в доменные модели
        viewModelScope.launch(Dispatchers.IO) {
            dao.getAllWorkouts().collect { entityList ->
                _exercises.value = entityList.map { it.toDomain() }
            }
        }
    }

    // Добавление нового упражнения через доменную модель
    fun addExercise(name: String, repetitions: Int, weight: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val exercise = WorkoutExercise(
                name = name,
                repetitions = repetitions,
                weight = weight
            )
            // Используем твой маппер toEntity(), который сам подставит id = 0 и timestamp
            dao.insertWorkout(exercise.toEntity())
        }
    }
}