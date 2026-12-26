package com.ascoding.cityguide.feature.places

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.ascoding.cityguide.model.Place
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** Часы, на которые можно отправить место. Есть только на Android: на остальных платформах ссылки нет. */
interface WatchLink {
    /** Рядом часы с нашим приложением. */
    val connected: Flow<Boolean>

    /** Отправляет место на часы; об успехе или ошибке сообщает сама. */
    suspend fun send(place: Place)
}

val LocalWatchLink = staticCompositionLocalOf<WatchLink?> { null }

/** Договорённость телефона и часов: одна и та же в обоих приложениях. */
object WatchProtocol {
    /** То же имя — в res/values/wear.xml часов: по нему телефон находит часы с приложением. */
    const val CAPABILITY = "cityguide_navigation"
    const val NAVIGATE_PATH = "/navigate"

    // Телефон и часы обновляются не одновременно: новые поля не должны ломать старую версию
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(place: Place): ByteArray = json.encodeToString(Place.serializer(), place).encodeToByteArray()

    fun decode(data: ByteArray): Place? =
        runCatching { json.decodeFromString(Place.serializer(), data.decodeToString()) }.getOrNull()
}

/** Значок часов: виден, только когда часы рядом. */
@Composable
internal fun WatchButton(place: Place) {
    val link = LocalWatchLink.current ?: return
    val connected by remember(link) { link.connected }.collectAsState(initial = false)
    if (!connected) return
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    IconButton(
        onClick = {
            sending = true
            scope.launch {
                try {
                    link.send(place)
                } finally {
                    sending = false
                }
            }
        },
        enabled = !sending,
    ) {
        Icon(WatchIcon, contentDescription = "Маршрут на часах")
    }
}
