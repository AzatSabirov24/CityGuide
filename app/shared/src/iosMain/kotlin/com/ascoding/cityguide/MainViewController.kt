package com.ascoding.cityguide

import androidx.compose.ui.window.ComposeUIViewController
import com.ascoding.cityguide.feature.places.googlePlaceCardFactory
import platform.UIKit.UIViewController

fun MainViewController(googlePlaceCard: ((googleId: String, onError: () -> Unit) -> UIViewController)?): UIViewController {
    googlePlaceCardFactory = googlePlaceCard
    return ComposeUIViewController { App() }
}
