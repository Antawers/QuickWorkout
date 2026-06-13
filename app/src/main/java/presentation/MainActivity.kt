package presentation

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.ui.theme.QuickWorkoutTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QuickWorkoutTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF121212) // Наш глубокий черный фон #121212
                ) {
                    Greeting()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Greeting(modifier: Modifier = Modifier) {
    // Твой оригинальный список упражнений с тестовыми данными
    val exercises = remember {
        listOf(
            WorkoutExercise(name = "Отжимания", todaySum = 50, yearlyGoal = 10000, yearlyProgress = 50),
            WorkoutExercise(name = "Подтягивания", todaySum = 12, yearlyGoal = 2500, yearlyProgress = 12)
        )
    }

    // Состояния для управления интерактивной шторкой [cite: 7]
    var showBottomSheet by remember { mutableStateOf(false) }
    var selectedExercise by remember { mutableStateOf<WorkoutExercise?>(null) }
    var inputText by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Текст-заголовок тренировки
        Text(
            text = "13.06.2026",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )

        // Цикл отрисовки карточек [cite: 3]
        exercises.forEach { exercise ->
            ExerciseCard(
                exercise = exercise,
                onClick = {
                    selectedExercise = exercise
                    inputText = "" // Очищаем поле ввода для нового подхода [cite: 11]
                    showBottomSheet = true // Открываем шторку [cite: 7]
                }
            )
        }
    }

    // ИНТЕРАКТИВНАЯ ШТОРКА (Вне основного Column) [cite: 7]
    if (showBottomSheet && selectedExercise != null) {
        ModalBottomSheet(
            onDismissRequest = { showBottomSheet = false },
            containerColor = Color(0xFF1E1E1E) // Наш фирменный темно-серый цвет плиток #1E1E1E [cite: 21]
        ) {
            // Вызываем клавиатуру автоматически при открытии шторки [cite: 7]
            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 36.dp, start = 16.dp, end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Динамический заголовок шторки [cite: 4]
                Text(
                    text = selectedExercise!!.name.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )

                // Поле ввода TextField с автофокусом и цифровой клавиатурой
                TextField(
                    value = inputText,
                    onValueChange = { newValue ->
                        if (newValue.all { it.isDigit() } && newValue.length <= 4) {
                            inputText = newValue
                        }
                    },
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        color = Color(0xFF00E5FF), // Наш фирменный неоновый бирюзовый [cite: 21]
                        textAlign = TextAlign.Center
                    ),
                    placeholder = {
                        Text(
                            text = "0",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            color = Color.Gray
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number // Только крупные цифры [cite: 8]
                    ),
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color(0xFF00E5FF),
                        unfocusedIndicatorColor = Color.Gray
                    ),
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .focusRequester(focusRequester) // Привязываем пульт фокуса [cite: 7]
                )

                // Неоновая кнопка сохранения [cite: 9, 21]
                Button(
                    onClick = { showBottomSheet = false }, // На следующем этапе привяжем к ViewModel и Room [cite: 10]
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00E5FF), // Бирюзовый акцент #00E5FF [cite: 21]
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text(text = "СОХРАНИТЬ", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
fun ExerciseCard(exercise: WorkoutExercise, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }, // Клик по всей плитке запускает шторку [cite: 6, 7]
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1E1E1E) // Цвет плитки #1E1E1E [cite: 21]
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = exercise.name.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Text(
                text = "Сегодня: ${exercise.todaySum}", // Берем реальное значение из класса [cite: 5]
                style = MaterialTheme.typography.bodyLarge,
                color = Color.Gray
            )

            // Твой бирюзовый прогресс-бар годовой цели [cite: 5, 21]
            if (exercise.yearlyGoal != null) { // Скрываем шкалу, если цель не задана [cite: 16]
                val progress = exercise.yearlyProgress.toFloat() / exercise.yearlyGoal.toFloat()
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF00E5FF), // Неоновый бирюзовый [cite: 21]
                    trackColor = Color(0xFF333333)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val remaining = exercise.yearlyGoal - exercise.yearlyProgress

                    // 1. Текст: Осталось до цели
                    Text(
                        text = "Осталось до цели: $remaining",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )

                    // 2. Текст: План на сегодня
                    Text(
                        text = "План на сегодня: ${remaining / 200}", // Временный расчет
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}

// Твой оригинальный класс данных без изменений [cite: 4]
data class WorkoutExercise(
    val name: String,
    val todaySum: Int,
    val yearlyGoal: Int?,
    val yearlyProgress: Int
)

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun QuickWorkoutPreview() {
    QuickWorkoutTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF121212)
        ) {
            Greeting()
        }
    }
}