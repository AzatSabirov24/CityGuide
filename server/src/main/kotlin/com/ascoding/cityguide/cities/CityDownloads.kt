package com.ascoding.cityguide.cities

import com.ascoding.cityguide.model.City
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Добавление городов по просьбе пользователей. Импорт идёт от десятков секунд до минут,
 * поэтому работает в [scope] сервера, а клиент повторяет запрос, пока город не готов.
 *
 * @param import загружает город; null, если такого города нет.
 */
class CityDownloads(
    private val scope: CoroutineScope,
    private val wait: Duration = 5.seconds,
    private val import: suspend (String) -> City?,
) {
    sealed interface Status {
        data class Ready(val city: City) : Status
        data object InProgress : Status
        data object NotFound : Status

        /** Слишком много городов в очереди. */
        data object Busy : Status
    }

    private val jobs = mutableMapOf<String, Deferred<City?>>()

    /** Импортируем по одному: публичный Overpass не любит параллельные запросы. */
    private val queue = Mutex()

    /** Начинает импорт или присоединяется к идущему и немного ждёт. Бросает ошибку импорта. */
    suspend fun download(id: String): Status {
        val job = synchronized(jobs) {
            jobs[id] ?: run {
                if (jobs.values.count { it.isActive } >= MAX_ACTIVE) return Status.Busy
                scope.async { queue.withLock { import(id) } }.also { jobs[id] = it }
            }
        }
        withTimeoutOrNull(wait) { job.join() } ?: return Status.InProgress
        // Результат отдали — следующий запрос после ошибки начнёт заново
        synchronized(jobs) { jobs.remove(id, job) }
        return job.await()?.let(Status::Ready) ?: Status.NotFound
    }

    private companion object {
        const val MAX_ACTIVE = 3
    }
}
