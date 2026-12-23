package com.ascoding.cityguide.places

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.db.GeographyBboxPrefilter
import com.ascoding.cityguide.db.GeographyDistance
import com.ascoding.cityguide.db.GeographyWithin
import com.ascoding.cityguide.db.UnaccentContains
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.Photo
import com.ascoding.cityguide.model.Place
import org.jetbrains.exposed.v1.core.CustomStringFunction
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.between
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import java.time.OffsetDateTime

/** Параметры выборки мест. Всё, кроме города, необязательно. */
data class PlacesQuery(
    val cityId: String,
    /** null — любые. */
    val categories: List<Category>? = null,
    /** Название, вид места или кухня. */
    val text: String? = null,
    val bbox: BoundingBox? = null,
    /** Места в радиусе от точки; результат сортируется от ближних к дальним. */
    val near: GeoCircle? = null,
    val limit: Int = ApiContract.DEFAULT_PLACES_LIMIT,
)

interface PlacesRepository {
    suspend fun getPlaces(query: PlacesQuery): List<Place>

    suspend fun findPlace(id: String): Place?

    /**
     * Синхронизация мест одного города с источником: добавляет новые, обновляет
     * изменившиеся и удаляет те, которых больше нет в выгрузке. Места других
     * городов не затрагиваются. Возвращает число удалённых.
     */
    suspend fun replaceCityPlaces(cityId: String, places: List<Place>): Int
}

class PostgresPlacesRepository(
    private val database: Database,
) : PlacesRepository {

    override suspend fun getPlaces(query: PlacesQuery): List<Place> =
        suspendTransaction(database) {
            PlacesTable.selectAll()
                .where {
                    var condition: Op<Boolean> = PlacesTable.cityId eq query.cityId
                    query.categories?.let { list -> condition = condition and (PlacesTable.category inList list.map { it.apiName }) }
                    query.text?.let { condition = condition and matches(it) }
                    query.bbox?.let { bbox ->
                        condition = condition and
                            GeographyBboxPrefilter(PlacesTable, PlacesTable.LOCATION_COLUMN, bbox) and
                            PlacesTable.lon.between(bbox.minLon, bbox.maxLon) and
                            PlacesTable.lat.between(bbox.minLat, bbox.maxLat)
                    }
                    query.near?.let {
                        condition = condition and GeographyWithin(PlacesTable, PlacesTable.LOCATION_COLUMN, it)
                    }
                    condition
                }
                .apply {
                    // Сначала ближайшие: limit не должен отрезать то, что рядом
                    query.near?.let {
                        orderBy(GeographyDistance(PlacesTable, PlacesTable.LOCATION_COLUMN, it.center) to SortOrder.ASC)
                    }
                }
                // Если мест больше limit, отдаём случайные, но всегда одни и те же: они равномерно
                // покрывают карту. По алфавиту на ней были бы только места на «А»
                .orderBy(CustomStringFunction("md5", PlacesTable.id) to SortOrder.ASC)
                .limit(query.limit)
                .mapNotNull { it.toPlace() }
                .let { places -> if (query.near == null) places.sortedWith(byName) else places }
        }

    // Одно место бывает в двух соседних городах, но данные у него одинаковые
    override suspend fun findPlace(id: String): Place? = suspendTransaction(database) {
        PlacesTable.selectAll().where { PlacesTable.id eq id }.limit(1).firstOrNull()?.toPlace()
    }

    override suspend fun replaceCityPlaces(cityId: String, places: List<Place>): Int =
        suspendTransaction(database) {
            // Всё в одной транзакции: клиенты никогда не увидят «полуимпортированный» город.
            val syncStartedAt = OffsetDateTime.now()

            PlacesTable.batchUpsert(places, PlacesTable.cityId, PlacesTable.id) { place ->
                this[PlacesTable.id] = place.id
                this[PlacesTable.cityId] = cityId
                this[PlacesTable.name] = place.name
                this[PlacesTable.category] = place.category.apiName
                this[PlacesTable.lat] = place.lat
                this[PlacesTable.lon] = place.lon
                this[PlacesTable.address] = place.address
                this[PlacesTable.openingHours] = place.openingHours
                this[PlacesTable.phone] = place.phone
                this[PlacesTable.website] = place.website
                this[PlacesTable.instagram] = place.instagram
                this[PlacesTable.cuisine] = place.cuisine
                this[PlacesTable.kind] = place.kind
                this[PlacesTable.whatsapp] = place.whatsapp
                this[PlacesTable.telegram] = place.telegram
                this[PlacesTable.photoUrl] = place.photo?.url
                this[PlacesTable.photoPage] = place.photo?.page
                this[PlacesTable.photoCredit] = place.photo?.credit
                this[PlacesTable.updatedAt] = syncStartedAt
            }

            // Что не обновилось в этом импорте, исчезло из OSM. Только в пределах города!
            PlacesTable.deleteWhere {
                (PlacesTable.cityId eq cityId) and (PlacesTable.updatedAt less syncStartedAt)
            }
        }

    private val byName = compareBy(String.CASE_INSENSITIVE_ORDER, Place::name)

    private fun matches(text: String): Op<Boolean> {
        val byName: Op<Boolean> = UnaccentContains(listOf(PlacesTable.name), text)
        val byCuisine = cuisinesFor(text).map { UnaccentContains(listOf(PlacesTable.cuisine), it) }
        val byCategory = PlacesTable.category inList categoriesFor(text).map { it.apiName }
        return byCuisine.fold(byName or byCategory) { condition, cuisine -> condition or cuisine }
    }

    private fun ResultRow.toPlace(): Place? {
        // Неизвестная категория в базе (например, после удаления из enum) не должна ронять весь ответ
        val category = Category.fromApiName(this[PlacesTable.category]) ?: return null
        return Place(
            id = this[PlacesTable.id],
            name = this[PlacesTable.name],
            category = category,
            lat = this[PlacesTable.lat],
            lon = this[PlacesTable.lon],
            address = this[PlacesTable.address],
            openingHours = this[PlacesTable.openingHours],
            phone = this[PlacesTable.phone],
            website = this[PlacesTable.website],
            instagram = this[PlacesTable.instagram],
            cuisine = this[PlacesTable.cuisine],
            kind = this[PlacesTable.kind],
            whatsapp = this[PlacesTable.whatsapp],
            telegram = this[PlacesTable.telegram],
            photo = this[PlacesTable.photoUrl]?.let {
                Photo(it, this[PlacesTable.photoPage].orEmpty(), this[PlacesTable.photoCredit].orEmpty())
            },
        )
    }
}
