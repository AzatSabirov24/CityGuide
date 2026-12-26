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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
    ElevatedCard(Modifier.widthIn(max = 480.dp).fillMaxWidth(), shape = CardShape) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, top = 4.dp, end = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.place.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) { Icon(CloseIcon, contentDescription = "Закрыть") }
            }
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
                    Text(content.summary, style = MaterialTheme.typography.titleLarge)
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
            val action = Modifier.align(Alignment.End).padding(end = 12.dp)
            if (state.content is RouteContent.Error) {
                TextButton(onClick = onRetry, modifier = action) { Text("Повторить") }
            }
            if (state.content is RouteContent.Success && !state.following) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = action,
                ) {
                    // Свои маршруты — по открытым данным; кому нужны пробки и голосовая навигация, тому Google
                    OutlinedButton(onClick = { uriHandler.open(googleRouteUrl(state.place, state.mode)) }) {
                        Text("Google Карты", maxLines = 1, softWrap = false)
                    }
                    Button(onClick = onStart) { Text("В путь", maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}

/** «12 мин · 850 м» */
val RouteContent.Success.summary: String
    get() = if (remaining.distanceMeters < ARRIVED_METERS) {
        "Вы на месте"
    } else {
        "${formatDuration(remaining.durationSeconds)} · ${formatDistance(remaining.distanceMeters)}"
    }

private const val ARRIVED_METERS = 30

private val TravelMode.title: String
    get() = when (this) {
        TravelMode.FOOT -> "Пешком"
        TravelMode.CAR -> "На машине"
    }
