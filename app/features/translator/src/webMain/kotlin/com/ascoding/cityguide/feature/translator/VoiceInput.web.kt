@file:OptIn(ExperimentalWasmJsInterop::class)

package com.ascoding.cityguide.feature.translator

import androidx.compose.runtime.Composable
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

// Есть в Chrome и Safari; Firefox не умеет
@Composable
internal actual fun rememberVoiceInput(onResult: (String?) -> Unit, onDenied: () -> Unit): VoiceInput? =
    if (!isSpeechSupported()) null else VoiceInput { language ->
        recognize(language.code, onText = { onResult(it) }, onError = { onResult(null) })
    }

private fun isSpeechSupported(): Boolean = js("!!(window.SpeechRecognition || window.webkitSpeechRecognition)")

/** Повторное нажатие прерывает прежнюю запись: aborted — не ошибка. */
private fun recognize(language: String, onText: (String) -> Unit, onError: () -> Unit): Unit = js(
    """{
        if (window.voiceInput) window.voiceInput.abort();
        var recognition = new (window.SpeechRecognition || window.webkitSpeechRecognition)();
        window.voiceInput = recognition;
        recognition.lang = language;
        recognition.onresult = function (e) { onText(e.results[0][0].transcript); };
        recognition.onerror = function (e) { if (e.error !== "aborted") onError(); };
        recognition.start();
    }"""
)
