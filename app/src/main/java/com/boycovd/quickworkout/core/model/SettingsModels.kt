package com.boycovd.quickworkout.core.model

enum class DisplayMode { FULL, MINIMAL, FOCUS }

/** Every visual block can be switched off independently. Presets are just flag bundles. */
data class DisplayFlags(
    /** The separate weight tab is opt-in and off by default. */
    val showWeightTab: Boolean = false,
    /** Editing past-day entries is opt-in and off by default. */
    val allowStatsEditing: Boolean = false,
    val showSummary: Boolean = true,
    val showGoals: Boolean = true,
    val showProgress: Boolean = true,
    val showPlan: Boolean = true,
    val showStreak: Boolean = true,
    val showStatsTab: Boolean = true,
    val compactCards: Boolean = false,
    val valueOnly: Boolean = false,
) {
    companion object {
        val FULL = DisplayFlags()
        val MINIMAL = DisplayFlags(
            showSummary = false,
            showGoals = false,
            showProgress = false,
            showPlan = false,
            showStreak = false,
            compactCards = true,
        )
        val FOCUS = DisplayFlags(
            showSummary = false,
            showGoals = false,
            showProgress = false,
            showPlan = false,
            showStreak = false,
            showStatsTab = false,
            compactCards = true,
            valueOnly = true,
        )
    }
}

data class AppSettings(
    val displayMode: DisplayMode = DisplayMode.FULL,
    val displayFlags: DisplayFlags = DisplayFlags.FULL,
    /** User customisations are layered on top of the chosen preset. */
    val customFlags: DisplayFlags? = null,
    val focusItemId: Long? = null,
    /** Big top button: say "exercise + amount + fixation" and save in one action. */
    val fullVoiceMode: Boolean = false,
    /** Opt-in continuous listener: say the trigger word to dictate hands-free. */
    val handsFreeVoice: Boolean = false,
    /** Word that wakes the hands-free listener. */
    val voiceTrigger: String = "запиши",
    /** Say the number and this word into the input field to save without pressing a button. */
    val voiceCommand: String = "записать",
    /** Opt-in translucent, layered "liquid glass" card design. */
    val glassDesign: Boolean = false,
    val animationsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    /** Short "saved"/"deleted" messages. Off by default to keep the screen quiet. */
    val infoMessagesEnabled: Boolean = false,
    val darkTheme: Boolean = true,
    /** Opt-in "Тренировка" tab with a single "Моя тренировка" plan. */
    val workoutModeEnabled: Boolean = false,
    /** Shared rest between sets in seconds. Stored per field to allow per-exercise overrides later. */
    val workoutRestSeconds: Int = 60,
    /** Continuous hands-free listening for "готово [число]" during an exercise. */
    val workoutVoiceEnabled: Boolean = true,
    val workoutSoundEnabled: Boolean = true,
    val workoutVibrationEnabled: Boolean = true,
    /** Показывать только упражнения в плане тренировки (вместо привычек). */
    val showExercisesOnlyInPlan: Boolean = true,
) {
    val effectiveFlags: DisplayFlags
        get() = customFlags ?: when (displayMode) {
            DisplayMode.FULL -> displayFlags
            DisplayMode.MINIMAL -> DisplayFlags.MINIMAL.copy(showStatsTab = displayFlags.showStatsTab)
            DisplayMode.FOCUS -> DisplayFlags.FOCUS
        }

    fun withPreset(mode: DisplayMode): AppSettings = copy(
        displayMode = mode,
        customFlags = null,
    )
}
