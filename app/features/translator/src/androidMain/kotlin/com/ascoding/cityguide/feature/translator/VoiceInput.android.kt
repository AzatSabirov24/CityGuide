package com.ascoding.cityguide.feature.translator

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable

// Системный диалог сам записывает звук, поэтому разрешение на микрофон приложению не нужно
@Composable
internal actual fun rememberVoiceInput(onResult: (String?) -> Unit, onDenied: () -> Unit): VoiceInput? {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        when (result.resultCode) {
            Activity.RESULT_OK ->
                onResult(result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull())
            Activity.RESULT_CANCELED -> Unit
            else -> onResult(null)
        }
    }
    return VoiceInput { language ->
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.code)
        try {
            launcher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            // Телефон без сервисов Google
            onResult(null)
        }
    }
}
