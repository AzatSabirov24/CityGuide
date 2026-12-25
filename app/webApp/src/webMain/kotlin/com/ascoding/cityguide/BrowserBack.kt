@file:OptIn(ExperimentalWasmJsInterop::class)

package com.ascoding.cityguide

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

/** Кнопка «Назад» браузера закрывает открытый экран или панель, а не весь сайт. */
@Composable
fun BrowserBack() {
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher ?: return
    DisposableEffect(dispatcher) {
        val input = BrowserBackInput()
        dispatcher.addInput(input)
        onDispose { dispatcher.removeInput(input) }
    }
}

/**
 * Пока есть что закрывать, поверх страницы в истории браузера лежит запись-заглушка: «Назад» снимает её.
 * Закрытие кнопкой в приложении заглушку оставляет: следующее «Назад» пройдёт её насквозь.
 */
// ponytail: заглушка одна, поэтому «Вперёд» экраны не открывает; BrowserInput из navigationevent умеет, но он internal
private class BrowserBackInput : NavigationEventInput() {
    private var canClose = false

    override fun onAdded(dispatcher: NavigationEventDispatcher) = onGuardLeft {
        if (canClose) {
            // Под закрытым экраном может быть ещё один, поэтому заглушку возвращаем
            pushGuard()
            dispatchOnBackCompleted()
        } else {
            historyBack()
        }
    }

    override fun onHasEnabledHandlersChanged(hasEnabledHandlers: Boolean) {
        canClose = hasEnabledHandlers
        if (hasEnabledHandlers) pushGuard()
    }
}

private fun pushGuard(): Unit =
    js("{ if (history.state !== 'back-guard') history.pushState('back-guard', ''); }")

private fun onGuardLeft(action: () -> Unit): Unit =
    js("{ window.addEventListener('popstate', function () { if (history.state !== 'back-guard') action(); }); }")

private fun historyBack(): Unit = js("{ history.back(); }")
