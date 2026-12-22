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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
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
    // ViewModel переживает шторку, а старый запрос в новой шторке не нужен
    LaunchedEffect(Unit) { viewModel.onQueryChange("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        CityPicker(
            state = state,
            currentCityId = currentCityId,
            onQueryChange = viewModel::onQueryChange,
            onCitySelected = onCitySelected,
            onRetry = viewModel::onRetry,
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
            placeholder = { Text("Поиск: Алматы, Bangkok, Hà Nội…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        // Постоянная высота: иначе шторка прыгает, пока идёт поиск
        Box(Modifier.fillMaxWidth().height(280.dp)) {
            when (val content = state.content) {
                CitiesContent.Loading -> Centered { CircularProgressIndicator() }
                is CitiesContent.Error -> Centered {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(content.message, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
                        Button(onClick = onRetry) { Text("Повторить") }
                    }
                }
                is CitiesContent.Success ->
                    if (content.cities.isEmpty()) {
                        Centered { Text("Город не найден") }
                    } else {
                        CityList(content.cities, currentCityId, onCitySelected)
                    }
            }
        }
    }
}

@Composable
private fun CityList(cities: List<City>, currentCityId: String?, onCitySelected: (City) -> Unit) {
    LazyColumn {
        items(cities, key = { it.id }) { city ->
            val selected = city.id == currentCityId
            ListItem(
                leadingContent = { RadioButton(selected = selected, onClick = null) },
                supportingContent = { Text(city.country) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.selectable(selected, role = Role.RadioButton) { onCitySelected(city) },
            ) {
                Text(city.name)
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
