package com.ascoding.cityguide

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.cities.CityDownloads
import com.ascoding.cityguide.cities.CityFinder
import com.ascoding.cityguide.cities.FoundCity
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.model.Route
import com.ascoding.cityguide.model.TravelMode
import com.ascoding.cityguide.places.AddressFinder
import com.ascoding.cityguide.places.FakeCitiesRepository
import com.ascoding.cityguide.places.FakePlacesRepository
import com.ascoding.cityguide.routes.RouteService
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Тесты HTTP-слоя: разбор параметров и коды ответов. База подменена фейками. */
class ApplicationTest {

    private fun apiTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        application {
            val downloads = CityDownloads(CoroutineScope(Dispatchers.Default)) { id ->
                if (id == "N9") error("Overpass упал") else FakeCityFinder.find(id)?.city?.copy(available = true)
            }
            module(FakePlacesRepository(), FakeCitiesRepository(), FakeRouteService, FakeCityFinder, FakeAddressFinder, downloads, { place ->
                "google-id".takeIf { place.id == "node/1" }
            }) { text, from, to ->
                when (text) {
                    "лимит" -> null
                    "сбой" -> error("Google упал")
                    else -> "$from-$to: $text"
                }
            }
        }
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
    fun `google id is returned only for a known place found there`() = apiTest { client ->
        suspend fun google(id: String) = client.get(ApiContract.GOOGLE_PLACE_PATH) { parameter(ApiContract.PARAM_ID, id) }

        assertEquals("google-id", google("node/1").body<String>())
        assertEquals(HttpStatusCode.NoContent, google("node/2").status)
        assertEquals(HttpStatusCode.NoContent, google("node/404").status)
    }

    @Test
    fun `text is translated and bad requests are rejected`() = apiTest { client ->
        suspend fun translate(text: String, to: String = "en") = client.post(ApiContract.TRANSLATE_PATH) {
            parameter(ApiContract.PARAM_FROM, "ru")
            parameter(ApiContract.PARAM_TO, to)
            setBody(text)
        }

        assertEquals("ru-en: Где вокзал?", translate("Где вокзал?").bodyAsText())
        assertEquals(HttpStatusCode.OK, translate("я".repeat(ApiContract.MAX_TRANSLATE_LENGTH), "zh-CN").status)
        assertEquals(HttpStatusCode.BadRequest, translate("a".repeat(ApiContract.MAX_TRANSLATE_LENGTH + 1)).status)
        assertEquals(HttpStatusCode.PayloadTooLarge, translate("a".repeat(100_000)).status)
        assertEquals(HttpStatusCode.BadRequest, translate(" ").status)
        assertEquals(HttpStatusCode.BadRequest, translate("текст", "en&key=1").status)
        assertEquals(HttpStatusCode.ServiceUnavailable, translate("лимит").status)
        assertEquals(HttpStatusCode.BadGateway, translate("сбой").status)
    }

    @Test
    fun `several categories are accepted, one unknown returns 400`() = apiTest { client ->
        suspend fun places(categories: String) = client.get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CITY_ID, "almaty")
            parameter(ApiContract.PARAM_CATEGORY, categories)
        }

        assertEquals(setOf("node/1", "node/2"), places("cafe,food").body<List<Place>>().map { it.id }.toSet())
        assertEquals(HttpStatusCode.BadRequest, places("cafe,casino").status)
    }

    @Test
    fun `places are searched by text, too long query returns 400`() = apiTest { client ->
        suspend fun search(text: String) = client.get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CITY_ID, "almaty")
            parameter(ApiContract.PARAM_QUERY, text)
        }

        assertEquals(listOf("node/2"), search(" чай ").body<List<Place>>().map { it.id })
        assertEquals(HttpStatusCode.BadRequest, search("а".repeat(101)).status)
    }

    @Test
    fun `addresses are added to places, failure hides only addresses`() = apiTest { client ->
        suspend fun search(text: String, vararg extra: Pair<String, String>) = client.get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CITY_ID, "almaty")
            parameter(ApiContract.PARAM_QUERY, text)
            extra.forEach { (name, value) -> parameter(name, value) }
        }
        suspend fun ids(text: String, vararg extra: Pair<String, String>) = search(text, *extra).body<List<Place>>().map { it.id }

        assertEquals(listOf("way/10"), ids("Абая 10"))
        assertEquals(listOf("node/2", "way/10"), ids("чайх"))
        assertEquals(listOf("node/3"), ids("аптека")) // вид места, а не адрес
        assertEquals(emptyList(), ids("Абая 10", ApiContract.PARAM_NEAR to "76.90,43.22,500"))
        assertEquals(listOf("node/1"), ids("офейн"))
        assertEquals(HttpStatusCode.BadGateway, search("сбой").status)
    }

    @Test
    fun `building is found by point, errors are mapped to status codes`() = apiTest { client ->
        suspend fun building(at: String) = client.get(ApiContract.BUILDING_PATH) { parameter(ApiContract.PARAM_AT, at) }

        assertEquals("way/10", building("76.9468,43.2419").body<Place>().id)
        assertEquals(HttpStatusCode.BadRequest, building("76.9468").status)
        assertEquals(HttpStatusCode.BadGateway, building("0,0").status)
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

    @Test
    fun `world search returns known cities as available and merges duplicates`() = apiTest { client ->
        val found = client.get(ApiContract.CITY_SEARCH_PATH) { parameter(ApiContract.PARAM_QUERY, "а") }.body<List<City>>()

        assertEquals(listOf("almaty" to true, "N1" to false), found.map { it.id to it.available })
        assertEquals(HttpStatusCode.BadRequest, client.get(ApiContract.CITY_SEARCH_PATH).status)
    }

    @Test
    fun `city is downloaded, errors are mapped to status codes`() = apiTest { client ->
        suspend fun download(id: String) = client.post(ApiContract.cityPath(id))

        assertEquals(true, download("N1").body<City>().available)
        assertEquals("almaty", download("almaty").body<City>().id)
        assertEquals(HttpStatusCode.NotFound, download("N8").status)
        assertEquals(HttpStatusCode.BadGateway, download("N9").status)
        assertEquals(HttpStatusCode.BadRequest, download("paris").status)
    }

    @Test
    fun `route is returned and errors are mapped to status codes`() = apiTest { client ->
        suspend fun route(from: String, to: String, mode: String) = client.get(ApiContract.ROUTE_PATH) {
            parameter(ApiContract.PARAM_FROM, from)
            parameter(ApiContract.PARAM_TO, to)
            parameter(ApiContract.PARAM_MODE, mode)
        }

        val ok = route("76.945,43.238", "76.912,43.262", "foot")
        assertEquals(HttpStatusCode.OK, ok.status)
        assertEquals(GeoPoint(43.238, 76.945), ok.body<Route>().points.first())

        assertEquals(HttpStatusCode.BadRequest, client.get(ApiContract.ROUTE_PATH).status)
        assertEquals(HttpStatusCode.BadRequest, route("76.945", "76.9,43.2", "foot").status)
        assertEquals(HttpStatusCode.BadRequest, route("NaN,43.2", "76.9,43.2", "foot").status)
        assertEquals(HttpStatusCode.BadRequest, route("76.9,43.2", "76.9,43.2", "plane").status)
        assertEquals(HttpStatusCode.BadRequest, route("76.9,43.2", "100.5,13.7", "car").status) // другой город
        assertEquals(HttpStatusCode.NotFound, route("0,0", "0,0", "foot").status)
        assertEquals(HttpStatusCode.BadGateway, route("1,1", "1,1", "foot").status)
    }
}

private object FakeCityFinder : CityFinder {
    private fun city(id: String, lat: Double, lon: Double) =
        FoundCity(City(id, id, "Страна", lat, lon, available = false), id, id, BoundingBox(lon, lat, lon, lat))

    // Алматы, Стамбул и он же ещё одним объектом
    override suspend fun search(query: String) =
        listOf(city("R5", 43.24, 76.90), city("N1", 41.006, 28.976), city("R2", 41.01, 28.98))

    override suspend fun find(id: String) = search("").find { it.city.id == id }
}

private object FakeAddressFinder : AddressFinder {
    override suspend fun search(query: String, area: BoundingBox, withOrganizations: Boolean): List<Place> =
        if (query in setOf("офейн", "сбой")) error("Nominatim упал")
        else listOf(Place("way/10", "проспект Абая, 10", Category.ADDRESS, 43.2419, 76.9468))

    override suspend fun findBuilding(point: GeoPoint): Place =
        if (point.lon == 0.0) error("Nominatim упал") else search("", BoundingBox(0.0, 0.0, 1.0, 1.0), false).first()
}

private object FakeRouteService : RouteService {
    override suspend fun findRoute(from: GeoPoint, to: GeoPoint, mode: TravelMode): Route? = when (from.lon) {
        0.0 -> null
        1.0 -> error("сервис упал")
        else -> Route(1200, 900, listOf(from, to))
    }
}
