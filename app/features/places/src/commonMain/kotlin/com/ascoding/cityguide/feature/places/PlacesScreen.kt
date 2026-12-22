package com.ascoding.cityguide.feature.places

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascoding.cityguide.feature.places.location.rememberLocationRequester
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.Place

/** Точка входа экрана: подписывается на состояние ViewModel. */
@Composable
internal fun PlacesRoute(
    city: City,
    onChangeCity: () -> Unit,
    onOpenDetails: (Place) -> Unit,
    viewModel: PlacesViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val requestLocation = rememberLocationRequester(viewModel::onLocationResult)
    PlacesScreen(
        city = city,
        state = state,
        onCategorySelected = viewModel::onCategorySelected,
        onRadiusSelected = { radiusKm ->
            viewModel.onRadiusSelected(radiusKm)
            if (radiusKm != null) requestLocation()
        },
        onRetry = viewModel::onRetry,
        onChangeCity = onChangeCity,
        onOpenDetails = onOpenDetails,
    )
}

/** Главный экран города: карта, а список открывается поверх неё. Только отрисовка состояния. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesScreen(
    city: City,
    state: PlacesUiState,
    onCategorySelected: (Category) -> Unit,
    onRadiusSelected: (Int?) -> Unit,
    onRetry: () -> Unit,
    onChangeCity: () -> Unit,
    onOpenDetails: (Place) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(city.name) },
                actions = {
                    TextButton(onClick = onChangeCity) { Text("Сменить город") }
                    RadiusFilter(selectedKm = state.radiusKm, onSelected = onRadiusSelected)
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            CategoryChips(
                categories = state.categories,
                selected = state.selectedCategory,
                onSelected = onCategorySelected,
            )
            state.radiusKm?.let { RadiusLabel(it, state.radiusCenter?.origin) }
            if (isMapSupported) {
                MapWithList(city, state, onRetry, onOpenDetails)
            } else {
                PlacesContentOverlay(state, onRetry)
                (state.content as? PlacesContent.Success)?.let { PlacesList(it.places, onOpenDetails) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapWithList(
    city: City,
    state: PlacesUiState,
    onRetry: () -> Unit,
    onOpenDetails: (Place) -> Unit,
) {
    val places = (state.content as? PlacesContent.Success)?.places.orEmpty()
    var listOpen by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    // Сменили категорию или радиус — выбранного места в новом списке может не быть
    val selected = remember(places, selectedId) { places.find { it.id == selectedId } }

    Box(Modifier.fillMaxSize()) {
        PlacesMap(
            city = city,
            places = places,
            selected = selected,
            radiusKm = state.radiusKm,
            radiusCenter = state.radiusCenter,
            onPlaceClick = { selectedId = it },
        )
        PlacesContentOverlay(state, onRetry)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            // Снизу — отступ под подпись OpenStreetMap: по лицензии она должна быть видна
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 80.dp),
        ) {
            selected?.let { PlaceCard(it, onOpenDetails = { onOpenDetails(it) }, onClose = { selectedId = null }) }
            if (places.isNotEmpty()) {
                Button(onClick = { listOpen = true }) { Text("Списком: ${places.size}") }
            }
        }
    }

    if (listOpen) {
        ModalBottomSheet(onDismissRequest = { listOpen = false }) {
            PlacesList(
                places = places,
                onPlaceClick = { place ->
                    selectedId = place.id
                    listOpen = false
                },
            )
        }
    }
}

/** Загрузка, ошибка и пустой результат. */
@Composable
private fun PlacesContentOverlay(state: PlacesUiState, onRetry: () -> Unit) {
    when (val content = state.content) {
        PlacesContent.Loading -> CenteredBox { CircularProgressIndicator() }
        is PlacesContent.Error -> CenteredBox { Card { ErrorState(content.message, onRetry) } }
        is PlacesContent.Success -> if (content.places.isEmpty()) {
            CenteredBox {
                Card {
                    Text(
                        text = if (state.radiusKm == null) "Здесь пока ничего нет" else "В этом радиусе ничего нет",
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaceCard(place: Place, onOpenDetails: () -> Unit, onClose: () -> Unit) {
    ElevatedCard(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 4.dp)) {
            Text(place.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = place.address ?: place.category.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.align(Alignment.End)) {
                TextButton(onClick = onClose) { Text("Закрыть") }
                TextButton(onClick = onOpenDetails) { Text("Подробнее") }
            }
        }
    }
}

@Composable
private fun RadiusFilter(selectedKm: Int?, onSelected: (Int?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = FilterIcon,
                contentDescription = "Фильтр по расстоянию",
                tint = if (selectedKm != null) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (listOf(null) + radiusOptionsKm).forEach { km ->
                DropdownMenuItem(
                    text = { Text(if (km == null) "Весь город" else "До $km км") },
                    leadingIcon = { RadioButton(selected = km == selectedKm, onClick = null) },
                    onClick = {
                        expanded = false
                        onSelected(km)
                    },
                )
            }
        }
    }
}

@Composable
private fun RadiusLabel(radiusKm: Int, origin: RadiusOrigin?) {
    Text(
        text = when (origin) {
            null -> "Определяем ваше местоположение…"
            RadiusOrigin.USER -> "До $radiusKm км от вас"
            RadiusOrigin.CITY_CENTER_NO_LOCATION -> "До $radiusKm км от центра города: геолокация недоступна"
            RadiusOrigin.CITY_CENTER_USER_FAR -> "До $radiusKm км от центра города: вы не в этом городе"
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
    )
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
private fun PlacesList(places: List<Place>, onPlaceClick: (Place) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(places, key = { it.id }) { place ->
            ListItem(
                modifier = Modifier.clickable { onPlaceClick(place) },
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
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(24.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = onRetry) { Text("Повторить") }
    }
}

@Composable
private fun CenteredBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        content()
    }
}

internal val Category.title: String
    get() = when (this) {
        Category.FOOD -> "Еда"
        Category.CAFE -> "Кафе"
        Category.HOSPITAL -> "Больницы"
        Category.PHARMACY -> "Аптеки"
        Category.UNIVERSITY -> "Вузы"
    }

/** Material-иконка filter_list: ради одной иконки не тянем библиотеку иконок. */
private val FilterIcon: ImageVector by lazy {
    ImageVector.Builder("FilterList", 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes("M10,18h4v-2h-4v2zM3,6v2h18V6H3zM6,13h12v-2H6v2z"), fill = SolidColor(Color.Black))
        .build()
}
