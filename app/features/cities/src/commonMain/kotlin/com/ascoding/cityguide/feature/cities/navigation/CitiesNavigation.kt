package com.ascoding.cityguide.feature.cities.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.ascoding.cityguide.feature.cities.CityPickerRoute
import com.ascoding.cityguide.feature.cities.CityPickerViewModel
import com.ascoding.cityguide.feature.cities.data.CitiesRepository
import com.ascoding.cityguide.model.City
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.PolymorphicModuleBuilder

/** Ключ экрана выбора города в back stack. */
@Serializable
data object CityPickerKey : NavKey

/**
 * Регистрирует экран в навигации. Куда идти после выбора города, решает вызывающий код
 * через [onCitySelected]: фича не знает о других фичах.
 */
fun EntryProviderScope<NavKey>.cityPickerEntry(
    repository: CitiesRepository,
    onCitySelected: (City) -> Unit,
) {
    entry<CityPickerKey> {
        CityPickerRoute(
            onCitySelected = onCitySelected,
            // ViewModel привязана к записи back stack и очищается, когда запись удаляется
            viewModel = viewModel { CityPickerViewModel(repository) },
        )
    }
}

/** Регистрирует ключи фичи для сериализации back stack (нужно на iOS и Web, где нет рефлексии). */
fun PolymorphicModuleBuilder<NavKey>.citiesNavKeys() {
    subclass(CityPickerKey::class, CityPickerKey.serializer())
}
