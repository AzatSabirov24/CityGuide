package com.ascoding.cityguide.places

import com.ascoding.cityguide.db.DatabaseConfig
import com.ascoding.cityguide.db.DatabaseFactory
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.AfterClass
import org.junit.Before
import org.junit.BeforeClass
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Интеграционный тест на настоящем PostgreSQL + PostGIS.
 * Testcontainers поднимает чистый контейнер на время тестов, нужен запущенный Docker.
 * Заодно проверяются миграции Flyway: они применяются так же, как при старте сервера.
 */
class PostgresPlacesRepositoryTest {

    private val repository = PostgresPlacesRepository(database)

    @Before
    fun cleanTable() {
        transaction(database) { PlacesTable.deleteAll() }
    }

    @Test
    fun `places are filtered by category and sorted by name`() = runBlocking {
        repository.replaceAll(FakePlacesRepository.samplePlaces + cafe("node/10", "Абрикос"))

        val cafes = repository.getPlaces(Category.CAFE)

        assertEquals(listOf("Абрикос", "Кофейня"), cafes.map { it.name })
        assertTrue(cafes.all { it.category == Category.CAFE })
    }

    @Test
    fun `limit is applied`() = runBlocking {
        repository.replaceAll(FakePlacesRepository.samplePlaces)

        assertEquals(2, repository.getPlaces(category = null, limit = 2).size)
    }

    @Test
    fun `replaceAll updates existing places and removes missing ones`() = runBlocking {
        repository.replaceAll(listOf(cafe("node/1", "Старое название"), cafe("node/2", "Закрылось")))

        val removed = repository.replaceAll(listOf(cafe("node/1", "Новое название")))

        assertEquals(1, removed)
        assertEquals(listOf("Новое название"), repository.getPlaces(Category.CAFE).map { it.name })
    }

    private fun cafe(id: String, name: String) = Place(id, name, Category.CAFE, 43.24, 76.94)

    companion object {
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
