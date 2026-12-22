package com.ascoding.cityguide.feature.places.location

import androidx.compose.runtime.Composable
import com.ascoding.cityguide.model.GeoPoint

/**
 * Возвращает функцию, которая запрашивает местоположение (и разрешение, если его ещё нет).
 * В [onResult] приходит null, если пользователь отказал или местоположение определить не удалось.
 */
@Composable
internal expect fun rememberLocationRequester(onResult: (GeoPoint?) -> Unit): () -> Unit
