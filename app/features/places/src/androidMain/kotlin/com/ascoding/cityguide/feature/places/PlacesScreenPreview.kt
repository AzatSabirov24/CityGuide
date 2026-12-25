package com.ascoding.cityguide.feature.places

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.Place

@Preview
@Composable
private fun PlacesScreenPreview() {
    PlacesScreen(
        city = City("almaty", "Алматы", "Казахстан", 43.2389, 76.8897),
        state = PlacesUiState(
            content = PlacesContent.Success(
                listOf(Place("1", "Кофейня", Category.CAFE, 43.238, 76.945, "пр. Абая, 1")),
            ),
        ),
        route = null,
        location = null,
        onBuildRoute = {},
        onTravelModeSelected = {},
        onCloseRoute = {},
        onFollowingChanged = {},
        onFilterSelected = {},
        onSearch = {},
        onSearchClear = {},
        onRecentSelected = {},
        onRecentClear = {},
        onPlaceSelected = {},
        onBuildingClick = {},
        onFavoriteToggle = {},
        onResultsShown = {},
        onAreaVisible = {},
        onRadiusSelected = {},
        onMyLocationClick = {},
        onFocused = {},
        onLocationFailedShown = {},
        onRetry = {},
        onChangeCity = {},
        onOpenDetails = {},
    )
}
