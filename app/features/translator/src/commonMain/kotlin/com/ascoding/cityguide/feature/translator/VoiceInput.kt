package com.ascoding.cityguide.feature.translator

import androidx.compose.runtime.Composable

/**
 * Запускает распознавание речи на указанном языке; null там, где его нет.
 * [onResult] получает null, если распознать не удалось; после отмены не вызывается.
 */
@Composable
internal expect fun rememberVoiceInput(onResult: (String?) -> Unit): ((Language) -> Unit)?
