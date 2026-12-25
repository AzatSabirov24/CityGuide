package com.ascoding.cityguide

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.ascoding.cityguide.feature.cities.CityPickerSheet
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

/**
 * Экран поверх карты. Обычный переход убирает карту из композиции, и при возврате
 * она загружается заново — закрытие экрана от этого тормозит.
 */
private data class OverMapScene(
    val entry: NavEntry<NavKey>,
    override val previousEntries: List<NavEntry<NavKey>>,
) : OverlayScene<NavKey> {
    override val key: Any = entry.contentKey
    override val entries = listOf(entry)
    override val overlaidEntries = previousEntries
    override val content = @Composable { entry.Content() }
}

/** Карта — корень, всё остальное открывается поверх неё. */
private class OverMapStrategy : SceneStrategy<NavKey> {
    override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): Scene<NavKey>? =
        if (entries.size > 1) OverMapScene(entries.last(), entries.dropLast(1)) else null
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

        // Корень не убираем: при двойном нажатии «Закрыть» стек остался бы пустым
        val goBack: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

        NavDisplay(
            backStack = backStack,
            onBack = goBack,
            sceneStrategies = remember { listOf(OverMapStrategy()) },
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
                    favorites = AppContainer.favorites,
                    recent = AppContainer.recentPlaces,
                    onChangeCity = { cityPickerOpen = true },
                    onOpenDetails = { backStack.add(it) },
                    routeTo = { routeTo },
                    onRouteHandled = { routeTo = null },
                )
                placeDetailsEntry(
                    repository = AppContainer.placesRepository,
                    favorites = AppContainer.favorites,
                    onBuildRoute = { place ->
                        routeTo = place
                        goBack()
                    },
                    onBack = goBack,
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
