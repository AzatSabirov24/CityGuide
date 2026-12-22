package com.ascoding.cityguide.feature.places.location

import androidx.compose.runtime.Composable
import com.ascoding.cityguide.model.GeoPoint

// На десктопе в JVM нет API геолокации: радиус считается от центра города.
@Composable
internal actual fun rememberLocationRequester(onResult: (GeoPoint?) -> Unit): () -> Unit = { onResult(null) }
