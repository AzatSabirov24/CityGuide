package com.ascoding.cityguide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.ui.places.PlacesContent
import com.ascoding.cityguide.ui.places.PlacesScreen
import com.ascoding.cityguide.ui.places.PlacesUiState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            App()
        }
    }
}

@Preview
@Composable
fun PlacesScreenPreview() {
    PlacesScreen(
        cityName = "Алматы",
        state = PlacesUiState(
            content = PlacesContent.Success(
                listOf(Place("1", "Кофейня", Category.CAFE, 43.238, 76.945, "пр. Абая, 1")),
            ),
        ),
        onCategorySelected = {},
        onRetry = {},
        onChangeCity = {},
    )
}
