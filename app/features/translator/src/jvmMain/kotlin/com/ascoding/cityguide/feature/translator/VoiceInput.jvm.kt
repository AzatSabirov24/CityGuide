package com.ascoding.cityguide.feature.translator

import androidx.compose.runtime.Composable

// В JVM нет распознавания речи
@Composable
internal actual fun rememberVoiceInput(onResult: (String?) -> Unit, onDenied: () -> Unit): VoiceInput? = null
