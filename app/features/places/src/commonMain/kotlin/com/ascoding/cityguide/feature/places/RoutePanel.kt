package com.ascoding.cityguide.feature.places

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ascoding.cityguide.model.TravelMode

/** Карточка маршрута поверх карты: способ, время и расстояние. */
@Composable
internal fun RoutePanel(
    state: RouteUiState,
    onStart: () -> Unit,
    onModeSelected: (TravelMode) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    ElevatedCard(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 4.dp)) {
            Text(
                text = state.place.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // В пути карта важнее: оставляем только время и расстояние
            if (!state.following) Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                TravelMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == state.mode,
                        onClick = { onModeSelected(mode) },
                        label = { Text(mode.title) },
                    )
                }
                // Открытых данных о транспорте по Алматы и Ханою нет — открываем 2ГИС или Google Карты
                AssistChip(
                    onClick = { uriHandler.open(transitRouteUrl(state.place)) },
                    label = { Text("Транспорт") },
                )
            }
            when (val content = state.content) {
                RouteContent.Loading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Строим маршрут…")
                }
                is RouteContent.Success -> {
                    val route = content.remaining
                    Text(
                        text = if (route.distanceMeters < ARRIVED_METERS) {
                            "Вы на месте"
                        } else {
                            "${formatDuration(route.durationSeconds)} · ${formatDistance(route.distanceMeters)}"
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (state.mode == TravelMode.CAR) {
                        Text(
                            text = "Без учёта пробок",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                is RouteContent.Error -> Text(content.message, color = MaterialTheme.colorScheme.error)
            }
            Row(Modifier.align(Alignment.End)) {
                // Ссылку на исправление карты требуют правила сервиса маршрутов FOSSGIS
                if (state.content is RouteContent.Success) {
                    TextButton(onClick = { uriHandler.open("https://www.openstreetmap.org/fixthemap") }) {
                        Text("Ошибка на карте?")
                    }
                }
                if (state.content is RouteContent.Error) TextButton(onClick = onRetry) { Text("Повторить") }
                TextButton(onClick = onClose) { Text("Закрыть") }
                if (state.content is RouteContent.Success && !state.following) {
                    Button(onClick = onStart) { Text("В путь") }
                }
            }
        }
    }
}

private const val ARRIVED_METERS = 30

private val TravelMode.title: String
    get() = when (this) {
        TravelMode.FOOT -> "Пешком"
        TravelMode.CAR -> "На машине"
    }
