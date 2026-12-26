package com.ascoding.cityguide.feature.translator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.feature.translator.data.TranslatorRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TranslatorUiState(
    val text: String = "",
    val from: Language = Language.RUSSIAN,
    val to: Language = Language.ENGLISH,
    /** null, пока не переводили или текст с тех пор изменился. */
    val result: TranslationResult? = null,
)

sealed interface TranslationResult {
    data object Loading : TranslationResult
    data class Success(val text: String) : TranslationResult
    data class Error(val message: String) : TranslationResult
}

class TranslatorViewModel(private val repository: TranslatorRepository) : ViewModel() {

    private val _state = MutableStateFlow(TranslatorUiState())
    val state: StateFlow<TranslatorUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** Начали писать на языке перевода — меняем стороны местами. */
    fun onTextChange(text: String) = change {
        val typed = it.copy(text = text.take(ApiContract.MAX_TRANSLATE_LENGTH))
        if (it.from.looksLikeOther(typed.text, it.to)) typed.copy(from = it.to, to = it.from) else typed
    }

    /**
     * Сказанное заменяет прежний текст: голосом обычно вводят уже следующую фразу.
     * Язык речи выбран заранее, поэтому здесь его не угадываем. null — распознать не удалось.
     */
    fun onVoiceResult(speech: String?) {
        if (speech.isNullOrBlank()) {
            showVoiceError("Не удалось распознать речь")
        } else {
            change { it.copy(text = speech.trim().take(ApiContract.MAX_TRANSLATE_LENGTH)) }
        }
    }

    fun onVoiceDenied() =
        showVoiceError("Нет доступа к микрофону или распознаванию речи. Разрешите его в настройках телефона")

    private fun showVoiceError(message: String) {
        job?.cancel()
        _state.update { it.copy(result = TranslationResult.Error(message)) }
    }

    /** Выбрали язык другой стороны — меняем стороны местами. */
    fun onFromSelected(language: Language) =
        change { if (language == it.to) it.copy(from = it.to, to = it.from) else it.copy(from = language) }

    fun onToSelected(language: Language) =
        change { if (language == it.from) it.copy(from = it.to, to = it.from) else it.copy(to = language) }

    /** Готовый перевод становится исходным текстом: так удобно отвечать собеседнику. */
    fun onSwap() = change {
        val translated = (it.result as? TranslationResult.Success)?.text ?: it.text
        it.copy(text = translated.take(ApiContract.MAX_TRANSLATE_LENGTH), from = it.to, to = it.from)
    }

    /** Только по кнопке, а не при наборе: Google считает каждый отправленный символ. */
    fun onTranslate() {
        val request = _state.value
        val text = request.text.trim()
        if (text.isEmpty()) return
        job?.cancel()
        _state.update { it.copy(result = TranslationResult.Loading) }
        job = viewModelScope.launch {
            val result = try {
                repository.translate(text, request.from.code, request.to.code)
                    ?.let(TranslationResult::Success)
                    ?: TranslationResult.Error("Переводчик сейчас недоступен")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                TranslationResult.Error("Не удалось перевести. Попробуйте ещё раз")
            }
            _state.update { it.copy(result = result) }
        }
    }

    /** Прежний перевод к новому тексту или языку не относится. */
    private fun change(transform: (TranslatorUiState) -> TranslatorUiState) {
        val changed = transform(_state.value)
        // Поле ввода сообщает и о том же самом тексте
        if (changed == _state.value) return
        job?.cancel()
        _state.value = changed.copy(result = null)
    }
}
