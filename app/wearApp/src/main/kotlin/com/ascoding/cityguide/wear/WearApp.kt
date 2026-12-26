package com.ascoding.cityguide.wear

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SwipeToDismissBox
import com.ascoding.cityguide.feature.places.RouteViewModel
import com.ascoding.cityguide.feature.places.location.rememberLocationRequester
import com.ascoding.cityguide.model.Place

/**
 * Два экрана: поиск и, когда место выбрано, навигация до него пешком.
 * [fromPhone] — место, отправленное с телефона: маршрут до него строится сразу.
 */
@Composable
fun WearApp(
    searchViewModel: SearchViewModel,
    routeViewModel: RouteViewModel,
    fromPhone: Place?,
    onFromPhoneHandled: () -> Unit,
    onExit: () -> Unit,
) {
    val search by searchViewModel.state.collectAsStateWithLifecycle()
    val route by routeViewModel.state.collectAsStateWithLifecycle()
    val requestNotifications = rememberNotificationPermissionRequester()
    val requestLocation = rememberLocationRequester {
        searchViewModel.onLocation(it)
        routeViewModel.onLocation(it)
        // После вопроса о геолокации: два системных окна сразу не показать
        requestNotifications()
    }
    // Спрашиваем сразу: по местоположению сортируем найденное, а маршрут потом строится без ожидания
    var locationRequested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!locationRequested) {
            locationRequested = true
            requestLocation()
        }
    }
    val searchFor = { text: String ->
        searchViewModel.search(text)
        // При запуске могли не определить, например в помещении
        if (!searchViewModel.hasLocation) requestLocation()
    }
    val navigateTo = { place: Place ->
        routeViewModel.onRouteClick(place)
        routeViewModel.onFollowingChanged(true)
        requestLocation()
    }
    LaunchedEffect(fromPhone) {
        if (fromPhone != null) {
            navigateTo(fromPhone)
            onFromPhoneHandled()
        }
    }

    MaterialTheme {
        AppScaffold {
            when (val current = route) {
                null -> SwipeToDismissBox(onDismissed = onExit) { isBackground ->
                    if (!isBackground) SearchScreen(search, searchFor, navigateTo)
                }
                else -> NavigationScreen(
                    route = current,
                    onMove = routeViewModel::onMove,
                    onFollowingChanged = routeViewModel::onFollowingChanged,
                    onRetry = { navigateTo(current.place) },
                    onFinish = routeViewModel::onClose,
                )
            }
        }
    }
}
