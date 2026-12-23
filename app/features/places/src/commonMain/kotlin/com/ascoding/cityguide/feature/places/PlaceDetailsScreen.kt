package com.ascoding.cityguide.feature.places

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ascoding.cityguide.model.Photo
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
                title = { Text(place.kindTitle) },
                actions = { TextButton(onClick = onBack) { Text("Закрыть") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).widthIn(max = 640.dp).fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            place.photo?.let { PlacePhoto(it, place.name) }
            SelectionContainer { Text(place.name, style = MaterialTheme.typography.headlineMedium) }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (isMapSupported) onBuildRoute() else uriHandler.open(googleRouteUrl(place)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Построить маршрут") }
            Messengers(place)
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
        }
    }
}

@Composable
private fun PlacePhoto(photo: Photo, description: String) {
    val uriHandler = LocalUriHandler.current
    var failed by remember(photo) { mutableStateOf(false) }
    if (failed) return
    AsyncImage(
        model = photo.url,
        contentDescription = description,
        contentScale = ContentScale.Crop,
        onError = { failed = true },
        modifier = Modifier.fillMaxWidth().height(220.dp).clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
    // Автор и лицензия — обязательное условие Wikimedia
    Text(
        text = "Фото: ${photo.credit}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clickable(role = Role.Button) { uriHandler.open(photo.page) }.padding(vertical = 8.dp),
    )
}

/** Кнопки только там, где есть куда писать. */
@Composable
private fun Messengers(place: Place) {
    val uriHandler = LocalUriHandler.current
    val links = messengerLinks(place)
    if (links.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        links.forEach { (name, url) ->
            OutlinedButton(onClick = { uriHandler.open(url) }, modifier = Modifier.weight(1f)) { Text(name) }
        }
    }
}

/** Telegram открывает чат и по номеру, если владелец не запретил себя так находить. */
internal fun messengerLinks(place: Place): List<Pair<String, String>> = listOfNotNull(
    place.whatsapp?.let { "WhatsApp" to "https://wa.me/$it" },
    (place.telegram ?: place.whatsapp?.let { "+$it" })?.let { "Telegram" to "https://t.me/$it" },
)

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

/** Google не знает транспорт Алматы, поэтому там — 2ГИС. */
internal fun transitRouteUrl(place: Place): String =
    if (place.lat in 43.0..43.5 && place.lon in 76.5..77.4) "https://2gis.kz/almaty/directions/tab/bus/points/%7C${place.lon},${place.lat}"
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
