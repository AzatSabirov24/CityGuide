package com.ascoding.cityguide.feature.places

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.activity.compose.LocalActivity
import com.ascoding.cityguide.app.features.places.R
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.widget.PlaceDetailsFragment
import com.google.android.libraries.places.widget.PlaceDetailsFragment.Content
import com.google.android.libraries.places.widget.PlaceLoadListener
import com.google.android.libraries.places.widget.model.Orientation

internal actual val isGoogleCardSupported: Boolean
    get() = Places.isInitialized()

@Composable
internal actual fun GooglePlaceCard(googleId: String, onError: () -> Unit, modifier: Modifier) {
    val activity = LocalActivity.current as? FragmentActivity ?: return
    val currentOnError by rememberUpdatedState(onError)
    val containerId = remember { View.generateViewId() }
    AndroidView(factory = { FragmentContainerView(it).apply { id = containerId } }, modifier = modifier)
    DisposableEffect(googleId) {
        val fragment = PlaceDetailsFragment.newInstance(cardContent, Orientation.VERTICAL, R.style.GooglePlaceCard)
        fragment.setPlaceLoadListener(object : PlaceLoadListener {
            override fun onSuccess(place: Place) = Unit
            override fun onFailure(e: Exception) = currentOnError()
        })
        val fragments = activity.supportFragmentManager
        fragments.beginTransaction().replace(containerId, fragment).commitNowAllowingStateLoss()
        fragment.loadWithPlaceId(googleId)
        onDispose { fragments.beginTransaction().remove(fragment).commitAllowingStateLoss() }
    }
}

/** Без кода Plus: он только занимает место. */
private val cardContent = PlaceDetailsFragment.ALL_CONTENT - Content.PLUS_CODE
