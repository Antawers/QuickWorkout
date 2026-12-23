package com.boycovd.quickworkout.feature.dashboard

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.core.domain.VoiceCommand
import com.boycovd.quickworkout.core.domain.VoiceNumberParser
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.ui.theme.SurfaceDark
import com.boycovd.quickworkout.ui.util.LocalHaptics
import com.boycovd.quickworkout.ui.util.hapticClick

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputSheet(
    item: TrackerItem,
    voiceCommand: String,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by rememberSaveable(item.id) { mutableStateOf("") }
    var voiceError by rememberSaveable(item.id) { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val haptics = LocalHaptics.current

    fun submit(amount: Int) {
        haptics.tap()
        onSave(amount)
    }

    fun processValue(value: String) {
        if (voiceCommand.isNotBlank() && VoiceCommand.matches(value, voiceCommand)) {
            val cleaned = VoiceCommand.strip(value, voiceCommand)
            val amount = VoiceNumberParser.parse(cleaned)
                ?: cleaned.filter { it.isDigit() }.toIntOrNull()
            if (amount != null && amount > 0) {
                submit(amount)
                voiceError = false
            } else {
                text = ""
                voiceError = true
            }
            return
        }
        val digits = value.filter { it.isDigit() }
        text = digits
        if (digits.isNotBlank()) voiceError = false
    }

    val voice = rememberVoiceInput { result -> processValue(result.text) }

    LaunchedEffect(item.id) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Text(item.name, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = text,
                onValueChange = ::processValue,
                label = { Text("Количество, ${item.unitLabel}") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { text.toIntOrNull()?.takeIf { it > 0 }?.let(::submit) },
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = hapticClick { voice.launch() },
                enabled = voice.available,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (voice.available) "Голосовой ввод" else "Голосовой ввод недоступен")
            }
            if (voiceCommand.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Можно сказать «$voiceCommand» после числа — сохранится без нажатия",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (voiceError) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Не распознал число. Попробуйте ещё раз.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { text.toIntOrNull()?.takeIf { it > 0 }?.let(::submit) },
                enabled = text.toIntOrNull()?.let { it > 0 } ?: false,
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) {
                Text("Сохранить")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
