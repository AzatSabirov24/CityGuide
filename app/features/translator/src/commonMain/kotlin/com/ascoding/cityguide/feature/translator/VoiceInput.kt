package com.ascoding.cityguide.feature.translator

import androidx.compose.runtime.Composable

internal class VoiceInput(
    /** Идёт запись на нашем экране; у системного диалога и браузера индикатор свой. */
    val listening: Boolean = false,
    val supports: (Language) -> Boolean = { true },
    /** Начинает запись, а если она уже идёт — заканчивает. */
    val toggle: (Language) -> Unit,
)

/**
 * Распознавание речи; null там, где его нет.
 * [onResult] получает null, если распознать не удалось; после отмены не вызывается.
 * [onDenied] — пользователь запретил микрофон, и второй раз система уже не спросит.
 */
@Composable
internal expect fun rememberVoiceInput(onResult: (String?) -> Unit, onDenied: () -> Unit): VoiceInput?
