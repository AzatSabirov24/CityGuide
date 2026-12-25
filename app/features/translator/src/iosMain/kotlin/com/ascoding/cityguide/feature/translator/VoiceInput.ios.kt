package com.ascoding.cityguide.feature.translator

import androidx.compose.runtime.Composable

// ponytail: на iPhone диктовка есть в самой клавиатуре; своя кнопка потребует SFSpeechRecognizer и двух разрешений
@Composable
internal actual fun rememberVoiceInput(onResult: (String?) -> Unit): ((Language) -> Unit)? = null
