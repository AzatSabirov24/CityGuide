package com.ascoding.cityguide.feature.places

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ascoding.cityguide.model.Place

/**
 * Подробности о месте. Все данные уже есть в [place], отдельный запрос не нужен.
 * [onBuildRoute] показывает маршрут на нашей карте; где её нет, открываем Google Карты.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceDetailsScreen(place: Place, onBuildRoute: () -> Unit, onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(place.category.title) },
                actions = { TextButton(onClick = onBack) { Text("Закрыть") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).widthIn(max = 640.dp).fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            SelectionContainer { Text(place.name, style = MaterialTheme.typography.headlineMedium) }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (isMapSupported) onBuildRoute() else uriHandler.open(googleRouteUrl(place)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Построить маршрут") }
            Spacer(Modifier.height(8.dp))

            place.address?.let { DetailRow("Адрес", it) }
            place.openingHours?.let { DetailRow("Часы работы", formatOpeningHours(it)) }
            place.cuisine?.let { DetailRow("Кухня", formatCuisine(it)) }
            place.phone?.let { phone ->
                DetailRow("Телефон", phone) { uriHandler.open(phoneUrl(phone)) }
            }
            place.website?.let { url ->
                DetailRow("Сайт", url.substringAfter("://").removeSuffix("/")) { uriHandler.open(url) }
            }
            place.instagram?.let { account ->
                DetailRow("Instagram", "@$account") { uriHandler.open("https://www.instagram.com/$account/") }
            }

            TextButton(onClick = { uriHandler.open("https://www.openstreetmap.org/${place.id}") }) {
                Text("Данные OpenStreetMap: дополнить или исправить")
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, onClick: (() -> Unit)? = null) {
    val modifier = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Column(modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
    HorizontalDivider()
}

/** Универсальная ссылка: на телефоне откроется приложение карт, иначе — сайт. */
internal fun googleRouteUrl(place: Place): String =
    "https://www.google.com/maps/dir/?api=1&destination=${place.lat},${place.lon}"

/**
 * Google не знает транспорт Алматы, а 2ГИС — Бангкока и Ханоя.
 * ponytail: страну определяем по широте, при новых городах хранить сервис в City.
 */
internal fun transitRouteUrl(place: Place): String =
    if (place.lat > 40) "https://2gis.kz/almaty/directions/tab/bus/points/%7C${place.lon},${place.lat}"
    else googleRouteUrl(place) + "&travelmode=transit"

/** Номеров может быть несколько через запятую — звоним по первому. */
internal fun phoneUrl(phone: String): String =
    "tel:" + phone.substringBefore(',').filter { it.isDigit() || it == '+' }

/** openUri бросает исключение, если открыть ссылку нечем, например звонок на планшете. */
internal fun UriHandler.open(uri: String) {
    try {
        openUri(uri)
    } catch (_: Exception) {
    }
}
