package com.ascoding.cityguide.feature.cities

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ascoding.cityguide.feature.cities.data.CitiesRepository
import com.ascoding.cityguide.model.City

/** Выбор города в шторке поверх карты. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CityPickerSheet(
    repository: CitiesRepository,
    currentCityId: String?,
    onCitySelected: (City) -> Unit,
    onDismiss: () -> Unit,
) {
    val viewModel = viewModel { CityPickerViewModel(repository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    DisposableEffect(viewModel) {
        viewModel.onOpen()
        onDispose { viewModel.onClose() }
    }
    LaunchedEffect(state.world.downloaded) { state.world.downloaded?.let(onCitySelected) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        CityPicker(
            state = state,
            currentCityId = currentCityId,
            onQueryChange = viewModel::onQueryChange,
            onCitySelected = onCitySelected,
            onRetry = viewModel::onRetry,
            onSearchWorld = viewModel::onSearchWorld,
            onDownload = viewModel::onDownload,
        )
    }
}

@Composable
internal fun CityPicker(
    state: CityPickerUiState,
    currentCityId: String?,
    onQueryChange: (String) -> Unit,
    onCitySelected: (City) -> Unit,
    onRetry: () -> Unit,
    onSearchWorld: () -> Unit,
    onDownload: (City) -> Unit,
) {
    Column(Modifier.imePadding()) {
        Text(
            text = "Выберите город",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            placeholder = { Text("Любой город: Алматы, Стамбул…") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchWorld() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        DownloadStatus(state.world)
        // Постоянная высота: иначе шторка прыгает, пока идёт поиск
        Box(Modifier.fillMaxWidth().height(280.dp)) {
            when (val content = state.world.search ?: state.content) {
                CitiesContent.Loading -> Centered { CircularProgressIndicator() }
                is CitiesContent.Error -> Centered {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(content.message, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
                        Button(onClick = if (state.world.search != null) onSearchWorld else onRetry) { Text("Повторить") }
                    }
                }
                is CitiesContent.Success -> CityList(
                    cities = content.cities,
                    currentCityId = currentCityId,
                    canDownload = state.world.downloading == null,
                    onCitySelected = onCitySelected,
                    onDownload = onDownload,
                    // Сначала показываем загруженные города, а весь мир — по кнопке
                    onSearchWorld = onSearchWorld.takeIf { state.world.search == null && state.query.isNotBlank() },
                )
            }
        }
    }
}

@Composable
private fun DownloadStatus(world: WorldState) {
    val city = world.downloading
    if (city != null) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Добавляем город ${city.name}. Обычно это занимает около минуты", style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    } else if (world.downloadFailed) {
        Text(
            text = "Не удалось добавить город: источники данных перегружены. Попробуйте через пару минут",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun CityList(
    cities: List<City>,
    currentCityId: String?,
    canDownload: Boolean,
    onCitySelected: (City) -> Unit,
    onDownload: (City) -> Unit,
    onSearchWorld: (() -> Unit)?,
) {
    LazyColumn(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
        items(cities, key = { it.id }) { city ->
            val selected = city.id == currentCityId
            val subtitle = city.subtitle {
                it.nameLocal != null && it.name != it.nameLocal
            }
            ListItem(
                leadingContent = if (city.available) {
                    { RadioButton(selected = selected, onClick = null) }
                } else {
                    null
                },
                trailingContent = if (city.available) {
                    null
                } else {
                    { Button(onClick = { onDownload(city) }, enabled = canDownload) { Text("Добавить") } }
                },
                supportingContent = { Text(subtitle) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = if (city.available) {
                    Modifier.selectable(selected, role = Role.RadioButton) { onCitySelected(city) }
                } else {
                    Modifier
                },
            ) {
                Text(city.name)
            }
        }
        if (cities.isEmpty()) {
            item { Text("Город не найден", Modifier.padding(24.dp)) }
        }
        if (onSearchWorld != null) {
            item { FilledTonalButton(onClick = onSearchWorld) { Text("Искать среди всех городов мира") } }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

private fun City.subtitle(showLocalName: (City) -> Boolean): String =
    if (showLocalName(this)) "$nameLocal · $country" else country
