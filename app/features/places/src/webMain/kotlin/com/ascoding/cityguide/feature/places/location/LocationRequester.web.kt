@file:OptIn(ExperimentalWasmJsInterop::class)

package com.ascoding.cityguide.feature.places.location

import androidx.compose.runtime.Composable
import com.ascoding.cityguide.model.GeoPoint
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

// Браузер отдаёт геолокацию только на https и localhost, иначе сразу вызывает onError.
@Composable
internal actual fun rememberLocationRequester(onResult: (GeoPoint?) -> Unit): () -> Unit = {
    getCurrentPosition(
        onSuccess = { lat, lon -> onResult(GeoPoint(lat, lon)) },
        onError = { onResult(null) },
    )
}

private fun getCurrentPosition(onSuccess: (Double, Double) -> Unit, onError: () -> Unit): Unit = js(
    """{
        if (!navigator.geolocation) { onError(); return; }
        navigator.geolocation.getCurrentPosition(
            function (p) { onSuccess(p.coords.latitude, p.coords.longitude); },
            function () { onError(); },
            { maximumAge: 60000 }
        );
    }"""
)
