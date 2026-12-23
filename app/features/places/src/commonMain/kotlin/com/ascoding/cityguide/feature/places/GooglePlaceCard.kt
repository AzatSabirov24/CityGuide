package com.ascoding.cityguide.feature.places

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Карточка есть только в приложениях для Android и iOS, и только если при сборке был ключ Google. */
internal expect val isGoogleCardSupported: Boolean

/**
 * Готовая карточка Google: рейтинг, фото, часы, отзывы. Рисует её сам Google, данные к нам не попадают.
 * Каждый показ платный, поэтому только на экране подробностей.
 */
@Composable
internal expect fun GooglePlaceCard(googleId: String, onError: () -> Unit, modifier: Modifier)
