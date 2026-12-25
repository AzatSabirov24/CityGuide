package com.ascoding.cityguide

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.ascoding.cityguide.core.network.isDebugApp
import com.google.android.libraries.places.api.Places

/** FragmentActivity, потому что карточка Google — это фрагмент. */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Тема и карта всегда светлые, поэтому значки системы — тёмные даже в тёмной теме телефона
        val light = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = light, navigationBarStyle = light)
        super.onCreate(savedInstanceState)
        isDebugApp = BuildConfig.DEBUG
        // Фрагменты не сохраняем: карточка Google падает, когда Android восстанавливает её после
        // поворота, а экран и так создаёт её заново
        savedStateRegistry.unregisterSavedStateProvider("android:support:fragments")
        if (BuildConfig.GOOGLE_PLACES_KEY.isNotEmpty()) {
            Places.initializeWithNewPlacesApiEnabled(applicationContext, BuildConfig.GOOGLE_PLACES_KEY)
        }

        setContent {
            App()
        }
    }
}
