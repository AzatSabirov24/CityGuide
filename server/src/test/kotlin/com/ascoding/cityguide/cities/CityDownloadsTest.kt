package com.ascoding.cityguide.cities

import com.ascoding.cityguide.cities.CityDownloads.Status
import com.ascoding.cityguide.model.City
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.time.Duration.Companion.milliseconds

class CityDownloadsTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private fun city(id: String) = City(id, id, "Страна", 0.0, 0.0)

    @Test
    fun `repeated requests join one import, queue is limited`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val started = mutableListOf<String>()
        val downloads = CityDownloads(scope, wait = 100.milliseconds) { id ->
            started += id
            gate.await()
            city(id)
        }

        assertEquals(Status.InProgress, downloads.download("N1"))
        assertEquals(Status.InProgress, downloads.download("N1"))
        assertEquals(Status.InProgress, downloads.download("N2"))
        assertEquals(Status.InProgress, downloads.download("N3"))
        assertEquals(Status.Busy, downloads.download("N4"))
        assertEquals(listOf("N1"), started)

        gate.complete(Unit)
        assertEquals(Status.Ready(city("N1")), downloads.download("N1"))
        assertEquals(Status.Ready(city("N3")), downloads.download("N3"))
    }

    @Test
    fun `after a failure the import starts again`() = runBlocking {
        var attempt = 0
        val downloads = CityDownloads(scope) { id -> if (attempt++ == 0) error("Overpass упал") else city(id) }

        assertFails { downloads.download("N1") }
        assertEquals(Status.Ready(city("N1")), downloads.download("N1"))
    }
}
