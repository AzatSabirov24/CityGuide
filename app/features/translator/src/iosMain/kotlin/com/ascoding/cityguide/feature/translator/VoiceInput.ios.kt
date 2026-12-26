package com.ascoding.cityguide.feature.translator

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioApplication
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryRecord
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive
import platform.Foundation.NSLocale
import platform.Foundation.NSTimer
import platform.Speech.SFSpeechAudioBufferRecognitionRequest
import platform.Speech.SFSpeechRecognitionTask
import platform.Speech.SFSpeechRecognizer
import platform.Speech.SFSpeechRecognizerAuthorizationStatus
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** Готового окна записи, как на Android, у iOS нет: пишем и распознаём сами. */
@Composable
internal actual fun rememberVoiceInput(onResult: (String?) -> Unit, onDenied: () -> Unit): VoiceInput? {
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnDenied by rememberUpdatedState(onDenied)
    val listener = remember { SpeechListener({ currentOnResult(it) }, { currentOnDenied() }) }
    // Ушли с экрана или свернули приложение — микрофон не держим
    LifecycleStartEffect(listener) { onStopOrDispose { listener.cancel() } }
    return VoiceInput(listener.listening, supports = { it.speechLocale != null }, toggle = listener::toggle)
}

/** null — Apple этот язык не распознаёт. */
private val Language.speechLocale: String?
    get() = when (this) {
        Language.RUSSIAN -> "ru-RU"
        Language.ENGLISH -> "en-US"
        Language.ARABIC -> "ar-SA"
        Language.VIETNAMESE -> "vi-VN"
        Language.SPANISH -> "es-ES"
        Language.ITALIAN -> "it-IT"
        Language.CHINESE -> "zh-CN"
        Language.KOREAN -> "ko-KR"
        Language.GERMAN -> "de-DE"
        Language.THAI -> "th-TH"
        Language.TURKISH -> "tr-TR"
        Language.FRENCH -> "fr-FR"
        Language.JAPANESE -> "ja-JP"
        Language.KAZAKH, Language.GEORGIAN, Language.KYRGYZ, Language.UZBEK -> null
    }

/** Всё, кроме передачи звука, происходит на главном потоке. */
@OptIn(ExperimentalForeignApi::class)
private class SpeechListener(
    private val onResult: (String?) -> Unit,
    private val onDenied: () -> Unit,
) {
    var listening by mutableStateOf(false)
        private set

    /** Растёт с каждой попыткой: ответы на прежние разрешения и записи уже не нужны. */
    private var attempt = 0
    private var engine: AVAudioEngine? = null
    private var request: SFSpeechAudioBufferRecognitionRequest? = null
    private var task: SFSpeechRecognitionTask? = null
    private var timer: NSTimer? = null
    private var text = ""

    fun toggle(language: Language) {
        when {
            !listening -> askPermissions { start(language) }
            // Ещё ничего не сказали — просто отмена
            text.isEmpty() -> cancel()
            else -> stopRecording()
        }
    }

    fun cancel() {
        attempt++
        timer?.invalidate()
        timer = null
        task?.cancel()
        task = null
        request = null
        engine?.let {
            closeMicrophone(it)
            AVAudioSession.sharedInstance()
                .setActive(false, AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, null)
        }
        engine = null
        text = ""
        listening = false
    }

    /** Если уже отвечали, система сразу вернёт прежний ответ. */
    private fun askPermissions(onGranted: () -> Unit) {
        val current = ++attempt
        fun next(granted: Boolean, action: () -> Unit) = dispatch_async(dispatch_get_main_queue()) {
            if (current == attempt) if (granted) action() else onDenied()
        }
        SFSpeechRecognizer.requestAuthorization { status ->
            next(status == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusAuthorized) {
                AVAudioApplication.requestRecordPermissionWithCompletionHandler { next(it, onGranted) }
            }
        }
    }

    private fun start(language: Language) {
        val recognizer = SFSpeechRecognizer(NSLocale(language.speechLocale ?: return))
        val session = AVAudioSession.sharedInstance()
        val ready = recognizer.isAvailable() &&
            session.setCategory(AVAudioSessionCategoryRecord, null) &&
            session.setActive(true, null)
        if (!ready) return onResult(null)

        // Новый на каждую запись: прежний помнит формат старого микрофона, например наушников
        val newEngine = AVAudioEngine()
        engine = newEngine
        val newRequest = SFSpeechAudioBufferRecognitionRequest()
        request = newRequest
        val format = newEngine.inputNode.outputFormatForBus(0u)
        // Без микрофона формат пустой, и installTap уронил бы приложение
        if (format.sampleRate == 0.0 || format.channelCount == 0u) return finish(null)
        newEngine.inputNode.installTapOnBus(0u, bufferSize = 1024u, format = format) { buffer, _ ->
            buffer?.let(newRequest::appendAudioPCMBuffer)
        }
        newEngine.prepare()
        if (!newEngine.startAndReturnError(null)) return finish(null)

        listening = true
        val current = attempt
        task = recognizer.recognitionTaskWithRequest(newRequest) { result, error ->
            if (current == attempt) {
                val heard = result?.bestTranscription?.formattedString.orEmpty()
                val changed = heard.isNotEmpty() && heard != text
                if (changed) text = heard
                when {
                    error != null || result?.isFinal() == true -> finish(text)
                    // После остановки ждём только итог
                    changed && newEngine.running -> after(SILENCE_SECONDS, ::stopRecording)
                }
            }
        }
        after(START_SECONDS, ::stopRecording)
    }

    /** Итоговый текст точнее промежуточного, но ждём его недолго. */
    private fun stopRecording() {
        engine?.let(::closeMicrophone)
        request?.endAudio()
        after(FINAL_SECONDS) { finish(text) }
    }

    private fun finish(speech: String?) {
        cancel()
        onResult(speech)
    }

    private fun closeMicrophone(engine: AVAudioEngine) {
        engine.stop()
        engine.inputNode.removeTapOnBus(0u)
    }

    private fun after(seconds: Double, action: () -> Unit) {
        timer?.invalidate()
        timer = NSTimer.scheduledTimerWithTimeInterval(seconds, repeats = false) { action() }
    }

    private companion object {
        /** Сколько ждём первых слов. */
        const val START_SECONDS = 8.0

        /** Замолчали — фраза закончена. */
        const val SILENCE_SECONDS = 2.0
        const val FINAL_SECONDS = 2.0
    }
}
