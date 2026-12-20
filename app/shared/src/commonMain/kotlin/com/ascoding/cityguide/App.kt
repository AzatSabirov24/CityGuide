package com.ascoding.cityguide

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.ui.cities.CityPickerRoute
import com.ascoding.cityguide.ui.places.PlacesRoute

/**
 * Простая навигация на состоянии: выбран город — показываем места, нет — выбор города.
 * Следующим шагом заменится библиотекой навигации и сохранением выбранного города.
 */
@Composable
fun App() {
    MaterialTheme {
        var selectedCity by remember { mutableStateOf<City?>(null) }

        when (val city = selectedCity) {
            null -> CityPickerRoute(onCitySelected = { selectedCity = it })
            else -> PlacesRoute(city = city, onChangeCity = { selectedCity = null })
        }
    }
}
