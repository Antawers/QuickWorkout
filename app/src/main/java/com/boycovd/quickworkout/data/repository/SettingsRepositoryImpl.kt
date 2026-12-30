package com.boycovd.quickworkout.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.boycovd.quickworkout.core.domain.repository.SettingsRepository
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.DisplayFlags
import com.boycovd.quickworkout.core.model.DisplayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore("settings")

private object Keys {
    val MODE = stringPreferencesKey("display_mode")
    val CUSTOM = booleanPreferencesKey("custom_flags_enabled")
    val SHOW_WEIGHT_TAB = booleanPreferencesKey("show_weight_tab")
    val ALLOW_STATS_EDITING = booleanPreferencesKey("allow_stats_editing")
    val SHOW_SUMMARY = booleanPreferencesKey("show_summary")
    val SHOW_GOALS = booleanPreferencesKey("show_goals")
    val SHOW_PROGRESS = booleanPreferencesKey("show_progress")
    val SHOW_PLAN = booleanPreferencesKey("show_plan")
    val SHOW_STREAK = booleanPreferencesKey("show_streak")
    val SHOW_STATS = booleanPreferencesKey("show_stats")
    val COMPACT = booleanPreferencesKey("compact_cards")
    val VALUE_ONLY = booleanPreferencesKey("value_only")
    val FOCUS_ITEM = longPreferencesKey("focus_item_id")
    val FULL_VOICE_MODE = booleanPreferencesKey("full_voice_mode")
    val HANDS_FREE_VOICE = booleanPreferencesKey("hands_free_voice")
    val VOICE_TRIGGER = stringPreferencesKey("voice_trigger")
    val VOICE_COMMAND = stringPreferencesKey("voice_command")
    val GLASS_DESIGN = booleanPreferencesKey("glass_design")
    val ANIMATIONS = booleanPreferencesKey("animations")
    val HAPTICS = booleanPreferencesKey("haptics")
    val INFO_MESSAGES = booleanPreferencesKey("info_messages")
    val DARK = booleanPreferencesKey("dark_theme")
    val WORKOUT_MODE = booleanPreferencesKey("workout_mode")
    val WORKOUT_REST_SECONDS = stringPreferencesKey("workout_rest_seconds")
    val WORKOUT_VOICE = booleanPreferencesKey("workout_voice")
    val WORKOUT_SOUND = booleanPreferencesKey("workout_sound")
    val WORKOUT_VIBRATION = booleanPreferencesKey("workout_vibration")
    val SHOW_EXERCISES_ONLY_IN_PLAN = booleanPreferencesKey("show_exercises_only_in_plan")
}

class SettingsRepositoryImpl(private val context: Context) : SettingsRepository {
    override fun observe(): Flow<AppSettings> =
        context.settingsDataStore.data.map { read(it) }

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            write(prefs, transform(read(prefs)))
        }
    }

    override suspend fun replace(settings: AppSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs.clear()
            write(prefs, settings)
        }
    }

    private fun read(prefs: Preferences): AppSettings {
        val mode = runCatching { DisplayMode.valueOf(prefs[Keys.MODE] ?: "") }
            .getOrDefault(DisplayMode.FULL)
        val custom = if (prefs[Keys.CUSTOM] == true) {
            DisplayFlags(
                showWeightTab = prefs[Keys.SHOW_WEIGHT_TAB] ?: false,
                allowStatsEditing = prefs[Keys.ALLOW_STATS_EDITING] ?: false,
                showSummary = prefs[Keys.SHOW_SUMMARY] ?: true,
                showGoals = prefs[Keys.SHOW_GOALS] ?: true,
                showProgress = prefs[Keys.SHOW_PROGRESS] ?: true,
                showPlan = prefs[Keys.SHOW_PLAN] ?: true,
                showStreak = prefs[Keys.SHOW_STREAK] ?: true,
                showStatsTab = prefs[Keys.SHOW_STATS] ?: true,
                compactCards = prefs[Keys.COMPACT] ?: false,
                valueOnly = prefs[Keys.VALUE_ONLY] ?: false,
            )
        } else {
            null
        }
        return AppSettings(
            displayMode = mode,
            displayFlags = DisplayFlags.FULL,
            customFlags = custom,
            focusItemId = prefs[Keys.FOCUS_ITEM],
            fullVoiceMode = prefs[Keys.FULL_VOICE_MODE] ?: false,
            handsFreeVoice = prefs[Keys.HANDS_FREE_VOICE] ?: false,
            voiceTrigger = prefs[Keys.VOICE_TRIGGER] ?: "запиши",
            voiceCommand = prefs[Keys.VOICE_COMMAND] ?: "записать",
            glassDesign = prefs[Keys.GLASS_DESIGN] ?: false,
            animationsEnabled = prefs[Keys.ANIMATIONS] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            infoMessagesEnabled = prefs[Keys.INFO_MESSAGES] ?: false,
            darkTheme = prefs[Keys.DARK] ?: true,
            workoutModeEnabled = prefs[Keys.WORKOUT_MODE] ?: false,
            workoutRestSeconds = (prefs[Keys.WORKOUT_REST_SECONDS]?.toIntOrNull() ?: 60)
                .coerceIn(5, 600),
            workoutVoiceEnabled = prefs[Keys.WORKOUT_VOICE] ?: true,
            workoutSoundEnabled = prefs[Keys.WORKOUT_SOUND] ?: true,
            workoutVibrationEnabled = prefs[Keys.WORKOUT_VIBRATION] ?: true,
            showExercisesOnlyInPlan = prefs[Keys.SHOW_EXERCISES_ONLY_IN_PLAN] ?: true,
        )
    }

    private fun write(prefs: MutablePreferences, settings: AppSettings) {
        prefs[Keys.MODE] = settings.displayMode.name
        val custom = settings.customFlags
        prefs[Keys.CUSTOM] = custom != null
        if (custom != null) {
            prefs[Keys.SHOW_WEIGHT_TAB] = custom.showWeightTab
            prefs[Keys.ALLOW_STATS_EDITING] = custom.allowStatsEditing
            prefs[Keys.SHOW_SUMMARY] = custom.showSummary
            prefs[Keys.SHOW_GOALS] = custom.showGoals
            prefs[Keys.SHOW_PROGRESS] = custom.showProgress
            prefs[Keys.SHOW_PLAN] = custom.showPlan
            prefs[Keys.SHOW_STREAK] = custom.showStreak
            prefs[Keys.SHOW_STATS] = custom.showStatsTab
            prefs[Keys.COMPACT] = custom.compactCards
            prefs[Keys.VALUE_ONLY] = custom.valueOnly
        }
        if (settings.focusItemId == null) prefs.remove(Keys.FOCUS_ITEM)
        else prefs[Keys.FOCUS_ITEM] = settings.focusItemId
        prefs[Keys.FULL_VOICE_MODE] = settings.fullVoiceMode
        prefs[Keys.HANDS_FREE_VOICE] = settings.handsFreeVoice
        prefs[Keys.VOICE_TRIGGER] = settings.voiceTrigger
        prefs.remove(stringPreferencesKey("voice_fixation_mode"))
        prefs.remove(stringPreferencesKey("voice_fixation_word"))
        prefs[Keys.VOICE_COMMAND] = settings.voiceCommand
        prefs[Keys.GLASS_DESIGN] = settings.glassDesign
        prefs[Keys.ANIMATIONS] = settings.animationsEnabled
        prefs[Keys.HAPTICS] = settings.hapticsEnabled
        prefs[Keys.INFO_MESSAGES] = settings.infoMessagesEnabled
        prefs[Keys.DARK] = settings.darkTheme
        prefs[Keys.WORKOUT_MODE] = settings.workoutModeEnabled
        prefs[Keys.WORKOUT_REST_SECONDS] = settings.workoutRestSeconds.coerceIn(5, 600).toString()
        prefs[Keys.WORKOUT_VOICE] = settings.workoutVoiceEnabled
        prefs[Keys.WORKOUT_SOUND] = settings.workoutSoundEnabled
        prefs[Keys.WORKOUT_VIBRATION] = settings.workoutVibrationEnabled
        prefs[Keys.SHOW_EXERCISES_ONLY_IN_PLAN] = settings.showExercisesOnlyInPlan
    }
}
