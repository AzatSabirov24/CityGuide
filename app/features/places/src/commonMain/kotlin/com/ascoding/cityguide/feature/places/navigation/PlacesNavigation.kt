package com.ascoding.cityguide.feature.places.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.ascoding.cityguide.feature.places.ChipsScreen
import com.ascoding.cityguide.feature.places.PlaceDetailsScreen
import com.ascoding.cityguide.feature.places.PlacesRoute
import com.ascoding.cityguide.feature.places.PlacesViewModel
import com.ascoding.cityguide.feature.places.ProfileScreen
import com.ascoding.cityguide.feature.places.RouteViewModel
import com.ascoding.cityguide.feature.places.data.ChipSettings
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.feature.places.data.RoutesRepository
import com.ascoding.cityguide.feature.places.data.SavedPlaces
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.Place
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.PolymorphicModuleBuilder

/** Ключ экрана мест: город передаётся типизированным аргументом, без строковых маршрутов. */
@Serializable
data class PlacesKey(val city: City) : NavKey

/** Ключ экрана с подробностями: место уже загружено, передаём его целиком. */
@Serializable
data class PlaceDetailsKey(val place: Place, val cityId: String) : NavKey

@Serializable
data object ProfileKey : NavKey

/** Выбор чипсов, которые видны на карте. */
@Serializable
data object ChipsKey : NavKey

fun EntryProviderScope<NavKey>.placesEntry(
    repository: PlacesRepository,
    routesRepository: RoutesRepository,
    favorites: SavedPlaces,
    recent: SavedPlaces,
    chipSettings: ChipSettings,
    onChangeCity: () -> Unit,
    onOpenDetails: (PlaceDetailsKey) -> Unit,
    onOpenProfile: () -> Unit,
    /** Место, до которого попросили маршрут на экране подробностей. */
    routeTo: () -> Place?,
    onRouteHandled: () -> Unit,
) {
    entry<PlacesKey> { key ->
        PlacesRoute(
            city = key.city,
            onChangeCity = onChangeCity,
            onOpenDetails = { place -> onOpenDetails(PlaceDetailsKey(place, key.city.id)) },
            onOpenProfile = onOpenProfile,
            routeTo = routeTo(),
            onRouteHandled = onRouteHandled,
            // У каждой записи свой ViewModelStore: другой город — другая ViewModel
            viewModel = viewModel { PlacesViewModel(key.city, repository, favorites, recent, chipSettings) },
            routeViewModel = viewModel { RouteViewModel(routesRepository) },
        )
    }
}

fun EntryProviderScope<NavKey>.placeDetailsEntry(
    repository: PlacesRepository,
    favorites: SavedPlaces,
    onBuildRoute: (Place) -> Unit,
    onBack: () -> Unit,
) {
    entry<PlaceDetailsKey> { key ->
        val saved by favorites.places(key.cityId).collectAsStateWithLifecycle()
        PlaceDetailsScreen(
            place = key.place,
            repository = repository,
            favorite = saved.any { it.id == key.place.id },
            onFavoriteToggle = { favorites.toggle(key.cityId, key.place) },
            onBuildRoute = { onBuildRoute(key.place) },
            onBack = onBack,
        )
    }
}

fun EntryProviderScope<NavKey>.profileEntries(chipSettings: ChipSettings, onOpenChips: () -> Unit, onBack: () -> Unit) {
    entry<ProfileKey> {
        val chips by chipSettings.chips.collectAsStateWithLifecycle()
        ProfileScreen(chips, onOpenChips, onBack)
    }
    entry<ChipsKey> {
        val chips by chipSettings.chips.collectAsStateWithLifecycle()
        ChipsScreen(chips, chipSettings::toggle, chipSettings::reset, onBack)
    }
}

fun PolymorphicModuleBuilder<NavKey>.placesNavKeys() {
    subclass(PlacesKey::class, PlacesKey.serializer())
    subclass(PlaceDetailsKey::class, PlaceDetailsKey.serializer())
    subclass(ProfileKey::class, ProfileKey.serializer())
    subclass(ChipsKey::class, ChipsKey.serializer())
}
