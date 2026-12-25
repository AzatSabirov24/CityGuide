@file:OptIn(ExperimentalWasmJsInterop::class)

package com.ascoding.cityguide.feature.places

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.HtmlElementView
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js
import org.w3c.dom.HTMLElement

/** Ключ сайта сборка записывает в index.html: он отдельный от ключа приложений и работает только на нашем адресе. */
internal actual val isGoogleCardSupported: Boolean = hasGoogleKey()

@Composable
internal actual fun GooglePlaceCard(googleId: String, onError: () -> Unit, modifier: Modifier) {
    val currentOnError by rememberUpdatedState(onError)
    val dark = isSystemInDarkTheme()
    key(googleId, dark) {
        HtmlElementView(factory = { createCard(googleId, dark) { currentOnError() } }, modifier = modifier)
    }
}

private fun hasGoogleKey(): Boolean = js("!!window.googleWebKey")

/** Скрипт Google загружается один раз, при первой карточке. */
private fun createCard(googleId: String, dark: Boolean, onError: () -> Unit): HTMLElement = js(
    """{
        if (!window.googlePlaces) {
            window.googlePlaces = new Promise(function (resolve, reject) {
                window.onGooglePlaces = resolve;
                var script = document.createElement("script");
                script.src = "https://maps.googleapis.com/maps/api/js?loading=async&libraries=places&language=ru" +
                    "&callback=onGooglePlaces&key=" + encodeURIComponent(window.googleWebKey);
                script.onerror = function () { window.googlePlaces = null; reject(); };
                document.head.appendChild(script);
            });
        }
        var box = document.createElement("div");
        box.style.overflowY = "auto";
        window.googlePlaces.then(function () { return google.maps.importLibrary("places"); }).then(function () {
            var card = document.createElement("gmp-place-details");
            var request = document.createElement("gmp-place-details-place-request");
            request.setAttribute("place", googleId);
            card.appendChild(request);
            card.appendChild(document.createElement("gmp-place-all-content"));
            card.addEventListener("gmp-error", function () { onError(); });
            var surface = dark ? "#141218" : "#FEF7FF";
            card.style.cssText = "margin: 0 auto; border: none; color-scheme: " + (dark ? "dark" : "light") +
                "; background-color: " + surface + "; --gmp-mat-color-surface: " + surface +
                "; --gmp-mat-color-primary: " + (dark ? "#D0BCFF" : "#6750A4") +
                "; --gmp-mat-color-secondary-container: " + (dark ? "#4A4458" : "#E8DEF8") + ";";
            box.appendChild(card);
        }).catch(function () { onError(); });
        return box;
    }"""
)
