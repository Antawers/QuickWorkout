package presentation

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val viewModel: WorkoutViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF121212)
                ) {
                    WorkoutScreen(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun WorkoutScreen(viewModel: WorkoutViewModel) {
    // Подписываемся на состояние из ViewModel по самому свежему стандарту
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Передаем данные состояния и действия в наш UI-контейнер
    WorkoutContent(
        state = state,
        onExerciseClick = { exercise -> viewModel.onExerciseClicked(exercise) },
        onAmountChange = { text -> viewModel.onInputTextChanged(text) },
        onSaveClick = { viewModel.onSaveClicked() },
        onDismiss = { viewModel.onDismissBottomSheet() }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutContent(
    state: WorkoutState,
    onExerciseClick: (WorkoutExercise) -> Unit,
    onAmountChange: (String) -> Unit,
    onSaveClick: () -> Unit,
    onDismiss: () -> Unit
) {
    // 1. Создаем «маяк» для управления фокусом
    val focusRequester = remember { FocusRequester() }

    androidx.compose.material3.Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFF121212)
    ) { paddingValues ->
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Мои Тренировки",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }

            items(state.exercises) { exercise ->
                ExerciseCard(
                    exercise = exercise,
                    onClick = { onExerciseClick(exercise) }
                )
            }
        }
    }

    if (state.showBottomSheet && state.selectedExercise != null) {
        // 2. Триггер LaunchedEffect: сработает ОДИН РАЗ при появлении шторки на экране
        LaunchedEffect(state.selectedExercise) {
            focusRequester.requestFocus()
        }

        ModalBottomSheet(
            onDismissRequest = onDismiss,
            containerColor = Color(0xFF1E1E1E),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Крупное название упражнения
                Text(
                    text = state.selectedExercise.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                // Ультра-эргономичное поле ввода
                TextField(
                    value = state.inputText,
                    onValueChange = onAmountChange,
                    // Вместо длинного вопроса оставляем только крупную подсказку «0»
                    placeholder = {
                        Text(
                            "0",
                            color = Color.Gray,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    // 3. Привязываем наш маяк фокуса к этому полю
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    // Настраиваем тип клавиатуры (цифры) и меняем кнопку Enter на действие "Done" (Готово)
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    // 4. Перехватываем нажатие кнопки "Готово" на клавиатуре и вызываем сохранение
                    keyboardActions = KeyboardActions(
                        onDone = { onSaveClick() }
                    ),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF2D2D2D),
                        unfocusedContainerColor = Color(0xFF2D2D2D),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedIndicatorColor = Color(0xFF4CAF50) // Зеленая полоса при фокусе
                    )
                )

                // Кнопка сохранения (оставили как дублирующий силовой элемент)
                Button(
                    onClick = onSaveClick,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                ) {
                    Text(text = "СОХРАНИТЬ", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

// Новая карточка упражнения
@Composable
fun ExerciseCard(
    exercise: WorkoutExercise,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Верхняя строка: Название и сумма за сегодня
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "Сегодня: ${exercise.todaySum}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF4CAF50) // Зеленый акцент
                )
            }

            // Если у упражнения задана цель на год — показываем прогресс-бар
            if (exercise.yearlyGoal != null && exercise.yearlyGoal > 0) {
                // Вычисляем процент выполнения цели (от 0.0 до 1.0)
                val progressFraction =
                    exercise.yearlyProgress.toFloat() / exercise.yearlyGoal.toFloat()
                // Ограничиваем значение в пределах от 0f до 1f, чтобы не сломать графику
                val coercedProgress = progressFraction.coerceIn(0f, 1f)
                val percentage = (coercedProgress * 100).toInt()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Прогресс за год: ${exercise.yearlyProgress} / ${exercise.yearlyGoal}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                        Text(
                            text = "$percentage%",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }

                    // Современный плоский индикатор прогресса
                    LinearProgressIndicator(
                        progress = { coercedProgress },
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF4CAF50),
                        trackColor = Color(0xFF333333)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun QuickWorkoutPreview() {
    MaterialTheme {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF121212)
        ) {
            WorkoutContent(
                state = WorkoutState(
                    exercises = listOf(
                        WorkoutExercise(
                            name = "Отжимания (Превью)",
                            todaySum = 30,
                            yearlyGoal = 10000,
                            yearlyProgress = 1500
                        ),
                        WorkoutExercise(
                            name = "Подтягивания (Превью)",
                            todaySum = 10,
                            yearlyGoal = 2500,
                            yearlyProgress = 400
                        )
                    )
                ),
                onExerciseClick = {},
                onAmountChange = {},
                onSaveClick = {},
                onDismiss = {}
            )
        }
    }
}