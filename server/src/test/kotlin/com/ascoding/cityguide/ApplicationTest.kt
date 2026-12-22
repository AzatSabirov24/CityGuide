package com.ascoding.cityguide

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.places.FakeCitiesRepository
import com.ascoding.cityguide.places.FakePlacesRepository
import io.ktor.client.HttpClient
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

/** Тесты HTTP-слоя: разбор параметров и коды ответов. База подменена фейками. */
class ApplicationTest {

    private fun apiTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        application { module(FakePlacesRepository(), FakeCitiesRepository()) }
        block(createClient { install(ContentNegotiation) { json() } })
    }

    @Test
    fun `places are filtered by city and category`() = apiTest { client ->
        val response = client.get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CITY_ID, "almaty")
            parameter(ApiContract.PARAM_CATEGORY, Category.CAFE.apiName)
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val places = response.body<List<Place>>()
        assertTrue(places.isNotEmpty())
        assertTrue(places.all { it.category == Category.CAFE })
    }

    @Test
    fun `places are filtered by bbox`() = apiTest { client ->
        val places = client.get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CITY_ID, "almaty")
            parameter(ApiContract.PARAM_BBOX, BoundingBox(76.94, 43.23, 76.96, 43.245).toQueryValue())
        }.body<List<Place>>()

        assertEquals(setOf("node/1", "node/2"), places.map { it.id }.toSet())
    }

    @Test
    fun `places are filtered by radius`() = apiTest { client ->
        val places = client.get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CITY_ID, "almaty")
            parameter(ApiContract.PARAM_NEAR, GeoCircle(GeoPoint(43.238, 76.945), 1000).toQueryValue())
        }.body<List<Place>>()

        assertEquals(setOf("node/1", "node/2"), places.map { it.id }.toSet())
    }

    @Test
    fun `missing city returns 400 and unknown city returns 404`() = apiTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.get(ApiContract.PLACES_PATH).status)

        val unknown = client.get(ApiContract.PLACES_PATH) { parameter(ApiContract.PARAM_CITY_ID, "paris") }
        assertEquals(HttpStatusCode.NotFound, unknown.status)
    }

    @Test
    fun `invalid category, bbox or limit return 400`() = apiTest { client ->
        val invalidParams = listOf(
            ApiContract.PARAM_CATEGORY to "casino",
            ApiContract.PARAM_BBOX to "1,2,3",
            ApiContract.PARAM_NEAR to "76.9,43.2",
            ApiContract.PARAM_LIMIT to "0",
            ApiContract.PARAM_LIMIT to "${ApiContract.MAX_PLACES_LIMIT + 1}",
        )
        invalidParams.forEach { (name, value) ->
            val response = client.get(ApiContract.PLACES_PATH) {
                parameter(ApiContract.PARAM_CITY_ID, "almaty")
                parameter(name, value)
            }
            assertEquals(HttpStatusCode.BadRequest, response.status, "$name=$value")
        }
    }

    @Test
    fun `cities are listed and searched`() = apiTest { client ->
        val all = client.get(ApiContract.CITIES_PATH).body<List<City>>()
        assertEquals(2, all.size)

        val found = client.get(ApiContract.CITIES_PATH) { parameter(ApiContract.PARAM_QUERY, "банг") }
            .body<List<City>>()
        assertEquals(listOf("bangkok"), found.map { it.id })
    }
}
