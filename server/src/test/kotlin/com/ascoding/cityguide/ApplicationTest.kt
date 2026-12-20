package com.ascoding.cityguide

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.places.FakePlacesRepository
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ApplicationTest {

    private fun ApplicationTestBuilder.jsonClient() = createClient {
        install(ContentNegotiation) { json() }
    }

    @Test
    fun `places are filtered by category`() = testApplication {
        application { module(FakePlacesRepository()) }

        val response = jsonClient().get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CATEGORY, Category.CAFE.apiName)
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val places = response.body<List<Place>>()
        assertTrue(places.isNotEmpty())
        assertTrue(places.all { it.category == Category.CAFE })
    }

    @Test
    fun `all places are returned without category`() = testApplication {
        application { module(FakePlacesRepository()) }

        val places = jsonClient().get(ApiContract.PLACES_PATH).body<List<Place>>()

        assertEquals(Category.entries.toSet(), places.map { it.category }.toSet())
    }

    @Test
    fun `unknown category returns 400`() = testApplication {
        application { module(FakePlacesRepository()) }

        val response = client.get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CATEGORY, "casino")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }
}
