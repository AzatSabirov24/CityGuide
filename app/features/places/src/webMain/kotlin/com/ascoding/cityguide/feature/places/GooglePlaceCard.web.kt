package com.ascoding.cityguide.feature.places

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

internal actual val isGoogleCardSupported: Boolean = false

@Composable
internal actual fun GooglePlaceCard(googleId: String, onError: () -> Unit, modifier: Modifier) = Unit
