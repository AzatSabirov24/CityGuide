package com.ascoding.cityguide.feature.translator

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class TranslatorViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val vm by lazy {
        TranslatorViewModel { text, from, to ->
            delay(1000)
            when (text) {
                "лимит" -> null
                "сбой" -> error("нет сети")
                else -> "$from-$to: $text"
            }
        }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun editingCancelsOldTranslation() = runTest(dispatcher) {
        vm.onTextChange("вокзал")
        vm.onTranslate()
        advanceTimeBy(500)
        vm.onTextChange("вокзалы")
        advanceUntilIdle()
        assertNull(vm.state.value.result)
    }

    @Test
    fun swapPutsTranslationIntoInput() = runTest(dispatcher) {
        vm.onTextChange(" вокзал ")
        vm.onTranslate()
        advanceUntilIdle()
        vm.onSwap()
        assertEquals(TranslatorUiState("ru-en: вокзал", Language.ENGLISH, Language.RUSSIAN), vm.state.value)
    }

    @Test
    fun sameLanguageSwapsSides() {
        vm.onToSelected(Language.RUSSIAN)
        assertEquals(Language.ENGLISH to Language.RUSSIAN, vm.state.value.run { from to to })
    }

    @Test
    fun typingInTargetLanguageSwapsSides() {
        fun type(text: String) = vm.onTextChange(text).let { vm.state.value.from }

        assertEquals(Language.RUSSIAN, type("123, "))
        assertEquals(Language.ENGLISH, type("H"))
        assertEquals(Language.RUSSIAN, vm.state.value.to)
        assertEquals(Language.ENGLISH, type("Hello"))
        assertEquals(Language.RUSSIAN, type("Где"))
        // Название латиницей не делает фразу английской
        assertEquals(Language.RUSSIAN, type("Где Starbucks"))
        assertEquals(Language.ENGLISH, type("iPhone"))
        assertEquals(Language.RUSSIAN, type("iPhone где купить"))
        // У казахского тот же алфавит: не угадываем
        vm.onToSelected(Language.KAZAKH)
        assertEquals(Language.RUSSIAN, type("Сәлем"))
    }

    @Test
    fun hanIsSharedByChineseAndJapanese() {
        assertEquals(false, Language.CHINESE.looksLikeOther("東京", Language.JAPANESE))
        assertEquals(true, Language.CHINESE.looksLikeOther("東京はどこ", Language.JAPANESE))
    }

    @Test
    fun speechReplacesTextInChosenLanguage() = runTest(dispatcher) {
        vm.onTextChange("вокзал")
        vm.onTranslate()
        advanceUntilIdle()
        vm.onVoiceResult("Coffee Boom")
        assertEquals(TranslatorUiState("Coffee Boom"), vm.state.value)
        vm.onVoiceResult(null)
        assertEquals("Coffee Boom", vm.state.value.text)
        assertIs<TranslationResult.Error>(vm.state.value.result)
    }

    @Test
    fun deniedMicrophoneKeepsText() {
        vm.onTextChange("вокзал")
        vm.onVoiceDenied()
        assertEquals("вокзал", vm.state.value.text)
        assertIs<TranslationResult.Error>(vm.state.value.result)
    }

    @Test
    fun clearingRemovesTranslationAndKeepsLanguages() = runTest(dispatcher) {
        vm.onTextChange("station")
        vm.onTranslate()
        advanceUntilIdle()
        vm.onTextChange("")
        assertEquals(TranslatorUiState("", Language.ENGLISH, Language.RUSSIAN), vm.state.value)
    }

    @Test
    fun failuresAreShown() = runTest(dispatcher) {
        for (text in listOf("лимит", "сбой")) {
            vm.onTextChange(text)
            vm.onTranslate()
            advanceUntilIdle()
            assertIs<TranslationResult.Error>(vm.state.value.result)
        }
    }
}
