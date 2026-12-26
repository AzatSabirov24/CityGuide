package com.ascoding.cityguide.wear

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ascoding.cityguide.core.network.createHttpClient
import com.ascoding.cityguide.core.network.isDebugApp
import com.ascoding.cityguide.feature.places.RouteViewModel
import com.ascoding.cityguide.feature.places.WatchProtocol
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.feature.places.data.RoutesRepository
import com.ascoding.cityguide.model.Place

private val httpClient by lazy { createHttpClient() }

class MainActivity : ComponentActivity() {
    /** Место с телефона, до которого ещё не строили маршрут. */
    private var fromPhone by mutableStateOf<Place?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isDebugApp = BuildConfig.DEBUG
        // После поворота или смены темы intent прежний: маршрут по нему уже строили
        if (savedInstanceState == null) receive(intent)
        setContent {
            WearApp(
                searchViewModel = viewModel { SearchViewModel(PlacesRepository(httpClient)) },
                routeViewModel = viewModel { RouteViewModel(RoutesRepository(httpClient)) },
                fromPhone = fromPhone,
                onFromPhoneHandled = { fromPhone = null },
                onExit = ::finish,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        isShown = true
    }

    override fun onPause() {
        isShown = false
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        val place = intent.getByteArrayExtra(EXTRA_PLACE)?.let(WatchProtocol::decode) ?: return
        // Часы могли погаснуть: место прислали, чтобы сразу на него посмотреть
        setTurnScreenOn(true)
        PhoneMessageService.cancel(this)
        fromPhone = place
    }

    companion object {
        private const val EXTRA_PLACE = "place"

        /** Приложение на экране: место с телефона можно показать сразу, без уведомления. */
        var isShown = false
            private set

        fun navigateIntent(context: Context, place: Place): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_PLACE, WatchProtocol.encode(place))
                // Уже открытое приложение получает место в onNewIntent, а не открывается второй раз
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
