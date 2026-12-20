package com.ascoding.cityguide.feature.cities

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.ascoding.cityguide.model.City

@Preview
@Composable
private fun CityPickerScreenPreview() {
    CityPickerScreen(
        state = CityPickerUiState(
            content = CitiesContent.Success(
                listOf(
                    City("almaty", "Алматы", "Казахстан", 43.2389, 76.8897),
                    City("hanoi", "Ханой", "Вьетнам", 21.0285, 105.8542),
                ),
            ),
        ),
        onQueryChange = {},
        onCitySelected = {},
        onRetry = {},
    )
}
