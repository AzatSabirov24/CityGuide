package com.ascoding.cityguide.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ascoding.cityguide.core.network.createHttpClient
import com.ascoding.cityguide.core.network.isDebugApp
import com.ascoding.cityguide.feature.places.RouteViewModel
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.feature.places.data.RoutesRepository

private val httpClient by lazy { createHttpClient() }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isDebugApp = BuildConfig.DEBUG
        setContent {
            WearApp(
                searchViewModel = viewModel { SearchViewModel(PlacesRepository(httpClient)) },
                routeViewModel = viewModel { RouteViewModel(RoutesRepository(httpClient)) },
                onExit = ::finish,
            )
        }
    }
}
