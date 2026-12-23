package com.boycovd.quickworkout.core.model

data class VoiceFeedback(
    val message: String,
    val canUndo: Boolean = false,
    val isError: Boolean = false,
)
