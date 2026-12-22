package com.ascoding.cityguide.feature.places.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.ascoding.cityguide.feature.places.PlaceDetailsScreen
import com.ascoding.cityguide.feature.places.PlacesRoute
import com.ascoding.cityguide.feature.places.PlacesViewModel
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.Place
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.PolymorphicModuleBuilder

/** Ключ экрана мест: город передаётся типизированным аргументом, без строковых маршрутов. */
@Serializable
data class PlacesKey(val city: City) : NavKey

/** Ключ экрана с подробностями: место уже загружено, передаём его целиком. */
@Serializable
data class PlaceDetailsKey(val place: Place) : NavKey

fun EntryProviderScope<NavKey>.placesEntry(
    repository: PlacesRepository,
    onChangeCity: () -> Unit,
    onOpenDetails: (Place) -> Unit,
) {
    entry<PlacesKey> { key ->
        PlacesRoute(
            city = key.city,
            onChangeCity = onChangeCity,
            onOpenDetails = onOpenDetails,
            // У каждой записи свой ViewModelStore: другой город — другая ViewModel
            viewModel = viewModel { PlacesViewModel(key.city, repository) },
        )
    }
}

fun EntryProviderScope<NavKey>.placeDetailsEntry(onBack: () -> Unit) {
    entry<PlaceDetailsKey> { key -> PlaceDetailsScreen(place = key.place, onBack = onBack) }
}

fun PolymorphicModuleBuilder<NavKey>.placesNavKeys() {
    subclass(PlacesKey::class, PlacesKey.serializer())
    subclass(PlaceDetailsKey::class, PlaceDetailsKey.serializer())
}
