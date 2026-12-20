package com.ascoding.cityguide.feature.places.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.ascoding.cityguide.feature.places.PlacesRoute
import com.ascoding.cityguide.feature.places.PlacesViewModel
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.model.City
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.PolymorphicModuleBuilder

/** Ключ экрана мест: город передаётся типизированным аргументом, без строковых маршрутов. */
@Serializable
data class PlacesKey(val city: City) : NavKey

fun EntryProviderScope<NavKey>.placesEntry(
    repository: PlacesRepository,
    onChangeCity: () -> Unit,
) {
    entry<PlacesKey> { key ->
        PlacesRoute(
            city = key.city,
            onChangeCity = onChangeCity,
            // У каждой записи свой ViewModelStore: другой город — другая ViewModel
            viewModel = viewModel { PlacesViewModel(key.city.id, repository) },
        )
    }
}

fun PolymorphicModuleBuilder<NavKey>.placesNavKeys() {
    subclass(PlacesKey::class, PlacesKey.serializer())
}
