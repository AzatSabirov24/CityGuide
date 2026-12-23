package com.ascoding.cityguide

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.ascoding.cityguide.feature.cities.CityPickerSheet
import com.ascoding.cityguide.feature.places.navigation.PlaceDetailsKey
import com.ascoding.cityguide.feature.places.navigation.PlacesKey
import com.ascoding.cityguide.feature.places.navigation.placeDetailsEntry
import com.ascoding.cityguide.feature.places.navigation.placesEntry
import com.ascoding.cityguide.feature.places.navigation.placesNavKeys
import com.ascoding.cityguide.model.Place
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/**
 * Все ключи навигации. Back stack сохраняется через kotlinx.serialization,
 * а на iOS и Web нет рефлексии — поэтому подклассы NavKey регистрируются явно.
 */
private val navigationConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            placesNavKeys()
        }
    }
}

@Composable
fun App() {
    MaterialTheme {
        // Back stack — обычный список ключей, которым владеем мы сами
        val startCity = remember { LastCity.load() }
        val backStack = rememberNavBackStack(navigationConfig, PlacesKey(startCity))
        var cityPickerOpen by rememberSaveable { mutableStateOf(false) }
        // Передаёт место с экрана подробностей на карту
        var routeTo by remember { mutableStateOf<Place?>(null) }

        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            entryDecorators = listOf(
                // Сохранение rememberSaveable-состояния каждого экрана
                rememberSaveableStateHolderNavEntryDecorator(),
                // Свой ViewModelStore на каждую запись: ViewModel очищается при уходе с экрана
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                placesEntry(
                    repository = AppContainer.placesRepository,
                    routesRepository = AppContainer.routesRepository,
                    onChangeCity = { cityPickerOpen = true },
                    onOpenDetails = { place -> backStack.add(PlaceDetailsKey(place)) },
                    routeTo = { routeTo },
                    onRouteHandled = { routeTo = null },
                )
                placeDetailsEntry(
                    repository = AppContainer.placesRepository,
                    onBuildRoute = { place ->
                        routeTo = place
                        backStack.removeLastOrNull()
                    },
                    onBack = { backStack.removeLastOrNull() },
                )
            },
        )

        if (cityPickerOpen) {
            CityPickerSheet(
                repository = AppContainer.citiesRepository,
                currentCityId = (backStack.first() as? PlacesKey)?.city?.id,
                onCitySelected = { city ->
                    cityPickerOpen = false
                    LastCity.save(city)
                    // Карта — корень приложения: город меняем на месте, «Назад» к прежнему не ведёт
                    backStack[0] = PlacesKey(city)
                },
                onDismiss = { cityPickerOpen = false },
            )
        }
    }
}
