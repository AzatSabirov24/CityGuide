package com.ascoding.cityguide

import android.content.Context
import android.widget.Toast
import com.ascoding.cityguide.feature.places.WatchLink
import com.ascoding.cityguide.feature.places.WatchProtocol
import com.ascoding.cityguide.model.Place
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

/** Часы Wear OS с нашим приложением, найденные через Google Play Services. */
class PhoneWatchLink(private val context: Context) : WatchLink {
    private val capabilities = Wearable.getCapabilityClient(context)
    private val messages = Wearable.getMessageClient(context)

    override val connected: Flow<Boolean> = callbackFlow {
        val listener = CapabilityClient.OnCapabilityChangedListener { info -> trySend(info.nodes.isNotEmpty()) }
        capabilities.addListener(listener, WatchProtocol.CAPABILITY)
        send(watches().isNotEmpty())
        awaitClose { capabilities.removeListener(listener) }
    }.distinctUntilChanged()

    override suspend fun send(place: Place) {
        val all = watches()
        // Часы на руке подключены напрямую, остальные — через облако, и сообщение до них идёт дольше
        val watch = all.firstOrNull { it.isNearby } ?: all.firstOrNull()
        val sent = watch != null && runCatching {
            messages.sendMessage(watch.id, WatchProtocol.NAVIGATE_PATH, WatchProtocol.encode(place)).await()
        }.isSuccess
        val text = if (sent) "Маршрут открыт на часах" else "Не удалось связаться с часами"
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    /** Без Wear OS на телефоне Play Services отвечают ошибкой — значит, часов нет. */
    private suspend fun watches(): Set<Node> = runCatching {
        capabilities.getCapability(WatchProtocol.CAPABILITY, CapabilityClient.FILTER_REACHABLE).await().nodes
    }.getOrDefault(emptySet())
}
