package com.ascoding.cityguide.feature.places

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place

@Preview
@Composable
private fun PlacesScreenPreview() {
    PlacesScreen(
        cityName = "Алматы",
        state = PlacesUiState(
            content = PlacesContent.Success(
                listOf(Place("1", "Кофейня", Category.CAFE, 43.238, 76.945, "пр. Абая, 1")),
            ),
        ),
        onCategorySelected = {},
        onRadiusSelected = {},
        onRetry = {},
        onChangeCity = {},
    )
}
