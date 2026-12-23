package com.ascoding.cityguide.feature.places

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitViewController
import platform.UIKit.UIViewController

/** Создаёт карточку по ID места; второй параметр вызывается, если она не загрузилась. */
typealias GooglePlaceCardFactory = (googleId: String, onError: () -> Unit) -> UIViewController

/** Карточка Google написана на SwiftUI, поэтому её создаёт приложение. null, если нет ключа. */
var googlePlaceCardFactory: GooglePlaceCardFactory? = null

internal actual val isGoogleCardSupported: Boolean
    get() = googlePlaceCardFactory != null

@Composable
internal actual fun GooglePlaceCard(googleId: String, onError: () -> Unit, modifier: Modifier) {
    val create = googlePlaceCardFactory ?: return
    val currentOnError by rememberUpdatedState(onError)
    key(googleId) {
        UIKitViewController(factory = { create(googleId) { currentOnError() } }, modifier = modifier)
    }
}
