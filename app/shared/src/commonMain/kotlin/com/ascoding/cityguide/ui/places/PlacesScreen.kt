package com.ascoding.cityguide.ui.places

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ascoding.cityguide.AppContainer
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.Place

/** Точка входа экрана: создаёт ViewModel для города и подписывается на состояние. */
@Composable
fun PlacesRoute(
    city: City,
    onChangeCity: () -> Unit,
    // key: у каждого города своя ViewModel, иначе после смены города показался бы старый список
    viewModel: PlacesViewModel = viewModel(key = "places-${city.id}") {
        PlacesViewModel(city.id, AppContainer.placesRepository)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PlacesScreen(
        cityName = city.name,
        state = state,
        onCategorySelected = viewModel::onCategorySelected,
        onRetry = viewModel::onRetry,
        onChangeCity = onChangeCity,
    )
}

/** Stateless-экран: только отрисовка состояния, удобно для превью и тестов. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesScreen(
    cityName: String,
    state: PlacesUiState,
    onCategorySelected: (Category) -> Unit,
    onRetry: () -> Unit,
    onChangeCity: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(cityName) },
                actions = { TextButton(onClick = onChangeCity) { Text("Сменить город") } },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            CategoryChips(
                categories = state.categories,
                selected = state.selectedCategory,
                onSelected = onCategorySelected,
            )
            when (val content = state.content) {
                PlacesContent.Loading -> CenteredBox { CircularProgressIndicator() }
                is PlacesContent.Error -> ErrorState(content.message, onRetry)
                is PlacesContent.Success ->
                    if (content.places.isEmpty()) {
                        CenteredBox { Text("Здесь пока ничего нет") }
                    } else {
                        PlacesList(content.places)
                    }
            }
        }
    }
}

@Composable
private fun CategoryChips(
    categories: List<Category>,
    selected: Category,
    onSelected: (Category) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(categories) { category ->
            FilterChip(
                selected = category == selected,
                onClick = { onSelected(category) },
                label = { Text(category.title) },
            )
        }
    }
}

@Composable
private fun PlacesList(places: List<Place>) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(places, key = { it.id }) { place ->
            ListItem(
                supportingContent = place.address?.let { address -> { Text(address) } },
            ) {
                Text(place.name)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    CenteredBox {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text("Повторить") }
        }
    }
}

@Composable
private fun CenteredBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        content()
    }
}

private val Category.title: String
    get() = when (this) {
        Category.FOOD -> "Еда"
        Category.CAFE -> "Кафе"
        Category.HOSPITAL -> "Больницы"
        Category.PHARMACY -> "Аптеки"
        Category.UNIVERSITY -> "Вузы"
    }
