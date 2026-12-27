package com.ascoding.cityguide.places

import com.ascoding.cityguide.cities.CitiesTable
import com.ascoding.cityguide.cities.FoundCity
import com.ascoding.cityguide.cities.PostgresCitiesRepository
import com.ascoding.cityguide.db.DatabaseConfig
import com.ascoding.cityguide.db.DatabaseFactory
import com.ascoding.cityguide.google.CachedGooglePlaceFinder
import com.ascoding.cityguide.google.DisplayName
import com.ascoding.cityguide.google.GooglePlace
import com.ascoding.cityguide.google.LatLng
import com.ascoding.cityguide.google.LimitedTranslator
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.AfterClass
import org.junit.Before
import org.junit.BeforeClass
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Интеграционные тесты на настоящем PostgreSQL + PostGIS.
 * Testcontainers поднимает чистый контейнер на время тестов, нужен запущенный Docker.
 * Заодно проверяются миграции Flyway и справочник городов из V2.
 */
class PostgresPlacesRepositoryTest {

    private val places = PostgresPlacesRepository(database)
    private val cities = PostgresCitiesRepository(database)

    @Before
    fun cleanTable() {
        transaction(database) { PlacesTable.deleteAll() }
    }

    @Test
    fun `places are filtered by category and sorted by name`() = runBlocking {
        places.replaceCityPlaces(ALMATY, FakePlacesRepository.samplePlaces + cafe("node/10", "Абрикос"))

        val cafes = places.getPlaces(PlacesQuery(ALMATY, listOf(Category.CAFE)))

        assertEquals(listOf("Абрикос", "Кофейня"), cafes.map { it.name })
    }

    @Test
    fun `translation stops at the monthly limit`() = runBlocking {
        val translator = LimitedTranslator(database, monthlyLimit = 10) { text, _, _ -> text }

        assertEquals("123456", translator.translate("123456", "ru", "en"))
        assertNull(translator.translate("12345", "ru", "en"))
        assertEquals("1234", translator.translate("1234", "ru", "en"))
        assertNull(translator.translate("1", "ru", "en"))
    }

    @Test
    fun `google is asked once per place and within the limit`() = runBlocking {
        val (cafe, food) = FakePlacesRepository.samplePlaces
        var requests = 0
        val finder = CachedGooglePlaceFinder(database, monthlyLimit = 1) {
            requests++
            listOf(GooglePlace("g1", DisplayName("Кофейня Абая"), LatLng(cafe.lat, cafe.lon)))
        }
        places.replaceCityPlaces(ALMATY, listOf(cafe.copy(name = "Кофейня на Абая")))

        assertEquals("Кофейня на Абая", places.findPlace(cafe.id)?.name)
        repeat(2) { assertEquals("g1", finder.findId(cafe.copy(name = "Кофейня на Абая"))) }
        assertNull(finder.findId(food))
        assertEquals(1, requests)
    }

    @Test
    fun `search finds places by name, kind and cuisine`() = runBlocking {
        places.replaceCityPlaces(
            ALMATY,
            FakePlacesRepository.samplePlaces +
                cafe("node/10", "Ёлка") +
                cafe("node/11", "Папа").copy(cuisine = "italian;pizza"),
        )
        suspend fun search(text: String) = places.getPlaces(PlacesQuery(ALMATY, text = text)).map { it.name }

        assertEquals(listOf("Больница"), search("больницы"))
        assertEquals(listOf("Университет"), search("Вузы"))
        assertEquals(listOf("Ёлка"), search("елк"))
        assertEquals(listOf("Папа"), search("Пицца"))
        assertEquals(emptyList(), search("100%"))
    }

    @Test
    fun `details are saved and updated`() = runBlocking {
        val place = cafe("node/1", "Кафе").copy(
            openingHours = "24/7", phone = "+7 700", website = "https://a.kz", instagram = "a", cuisine = "pizza",
        )
        places.replaceCityPlaces(ALMATY, listOf(cafe("node/1", "Кафе")))
        places.replaceCityPlaces(ALMATY, listOf(place))

        assertEquals(listOf(place), places.getPlaces(PlacesQuery(ALMATY)))
    }

    @Test
    fun `limit is applied`() = runBlocking {
        places.replaceCityPlaces(ALMATY, FakePlacesRepository.samplePlaces)

        assertEquals(2, places.getPlaces(PlacesQuery(ALMATY, limit = 2)).size)
    }

    @Test
    fun `bbox returns only places inside the area`() = runBlocking {
        places.replaceCityPlaces(ALMATY, FakePlacesRepository.samplePlaces)

        // Прямоугольник вокруг «Кофейни» (76.945, 43.238) и «Чайханы» (76.950, 43.240)
        val inside = places.getPlaces(PlacesQuery(ALMATY, bbox = BoundingBox(76.94, 43.23, 76.96, 43.245)))

        assertEquals(setOf("Кофейня", "Чайхана"), inside.map { it.name }.toSet())
    }

    @Test
    fun `place just outside bbox is excluded`() = runBlocking {
        // Реальный случай: оператор && пропускал кафе в ~50 м за правой границей области
        val justOutside = Place("node/20", "Sketo", Category.CAFE, 43.2468113, 76.9605238)
        val inside = Place("node/21", "Внутри", Category.CAFE, 43.2400, 76.9500)
        places.replaceCityPlaces(ALMATY, listOf(justOutside, inside))

        val found = places.getPlaces(PlacesQuery(ALMATY, bbox = BoundingBox(76.94, 43.235, 76.96, 43.25)))

        assertEquals(listOf("Внутри"), found.map { it.name })
    }

    @Test
    fun `near returns places inside the radius, closest first`() = runBlocking {
        // 0,01° широты — около 1,11 км
        places.replaceCityPlaces(
            ALMATY,
            listOf(
                Place("node/30", "А далеко", Category.CAFE, 43.2600, 76.9450), // ~2,2 км
                Place("node/31", "Б рядом", Category.CAFE, 43.2480, 76.9450),  // ~0,9 км
                Place("node/32", "В здесь", Category.CAFE, 43.2401, 76.9450),
            ),
        )
        suspend fun near(radius: Int, limit: Int = 10) = places
            .getPlaces(PlacesQuery(ALMATY, near = GeoCircle(GeoPoint(43.2400, 76.9450), radius), limit = limit))
            .map { it.name }

        assertEquals(listOf("В здесь", "Б рядом"), near(1000))
        assertEquals(listOf("В здесь", "Б рядом", "А далеко"), near(5000))
        assertEquals(listOf("В здесь"), near(5000, limit = 1))
    }

    @Test
    fun `sync updates and removes places only within its city`() = runBlocking {
        places.replaceCityPlaces(ALMATY, listOf(cafe("node/1", "Старое название"), cafe("node/2", "Закрылось")))
        places.replaceCityPlaces(BANGKOK, listOf(cafe("node/100", "Bangkok cafe")))

        val removed = places.replaceCityPlaces(ALMATY, listOf(cafe("node/1", "Новое название")))

        assertEquals(1, removed)
        assertEquals(listOf("Новое название"), places.getPlaces(PlacesQuery(ALMATY)).map { it.name })
        // Импорт Алматы не задел Бангкок
        assertEquals(listOf("Bangkok cafe"), places.getPlaces(PlacesQuery(BANGKOK)).map { it.name })
    }

    @Test
    fun `cities are searched ignoring case and diacritics in any name`() = runBlocking {
        assertEquals(listOf("almaty", "bangkok", "hanoi"), cities.getCities().map { it.id }.sorted())

        assertEquals(listOf("hanoi"), cities.getCities("ha noi").map { it.id })   // Hà Nội
        assertEquals(listOf("bangkok"), cities.getCities("BANG").map { it.id })   // Bangkok
        assertEquals(listOf("almaty"), cities.getCities("алм").map { it.id })     // Алматы
        assertTrue(cities.getCities("100%").isEmpty())                            // % не шаблон
    }

    @Test
    fun `new city becomes available after import and can share places with a neighbour`() = runBlocking {
        val area = BoundingBox(76.8, 43.1, 77.2, 43.4)
        val city = City(
            id = "N1",
            name = "Талгар",
            country = "Казахстан",
            lat = 43.3,
            lon = 77.2,
            nameLocal = "Талғар",
        )
        cities.add(FoundCity(city.copy(available = false), "Talgar", "Талғар", area), listOf("ru", "en"))
        assertNull(cities.findImported("N1"))

        places.replaceCityPlaces(ALMATY, listOf(cafe("node/1", "Кафе")))
        places.replaceCityPlaces("N1", listOf(cafe("node/1", "Кафе")))
        cities.markImported("N1")

        assertEquals(city, cities.findImported("N1"))
        assertEquals(area, cities.getImportSources().single { it.id == "N1" }.area)
        assertEquals(1, places.getPlaces(PlacesQuery(ALMATY)).size)
        assertEquals(1, places.getPlaces(PlacesQuery("N1")).size)

        transaction(database) {
            PlacesTable.deleteAll()
            CitiesTable.deleteWhere { CitiesTable.id eq "N1" }
        }
        Unit
    }

    private fun cafe(id: String, name: String) = Place(id, name, Category.CAFE, 43.24, 76.94)

    companion object {
        private const val ALMATY = "almaty"
        private const val BANGKOK = "bangkok"

        private val postgis = PostgreSQLContainer(
            DockerImageName.parse("imresamu/postgis:18-3.6").asCompatibleSubstituteFor("postgres"),
        )

        private lateinit var database: Database

        @JvmStatic
        @BeforeClass
        fun startDatabase() {
            postgis.start()
            database = DatabaseFactory.connect(
                DatabaseConfig(url = postgis.jdbcUrl, user = postgis.username, password = postgis.password),
            )
        }

        @JvmStatic
        @AfterClass
        fun stopDatabase() {
            postgis.stop()
        }
    }
}
