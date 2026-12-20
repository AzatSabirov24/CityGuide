package com.ascoding.cityguide.ui.cities

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.ascoding.cityguide.model.City

@Composable
fun CityPickerRoute(
    onCitySelected: (City) -> Unit,
    viewModel: CityPickerViewModel = viewModel { CityPickerViewModel(AppContainer.citiesRepository) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CityPickerScreen(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onCitySelected = onCitySelected,
        onRetry = viewModel::onRetry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CityPickerScreen(
    state: CityPickerUiState,
    onQueryChange: (String) -> Unit,
    onCitySelected: (City) -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Выберите город") }) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Поиск: Алматы, Bangkok, Hà Nội…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            when (val content = state.content) {
                CitiesContent.Loading -> Centered { CircularProgressIndicator() }
                is CitiesContent.Error -> Centered {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(content.message, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onRetry) { Text("Повторить") }
                    }
                }
                is CitiesContent.Success ->
                    if (content.cities.isEmpty()) {
                        Centered { Text("Город не найден") }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(content.cities, key = { it.id }) { city ->
                                ListItem(
                                    supportingContent = { Text(city.country) },
                                    modifier = Modifier.clickable { onCitySelected(city) },
                                ) {
                                    Text(city.name)
                                }
                                HorizontalDivider()
                            }
                        }
                    }
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
