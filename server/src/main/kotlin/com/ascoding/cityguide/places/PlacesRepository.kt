package com.ascoding.cityguide.places

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import java.time.OffsetDateTime

interface PlacesRepository {
    suspend fun getPlaces(category: Category?, limit: Int = DEFAULT_LIMIT): List<Place>

    /**
     * Синхронизация с источником: добавляет новые места, обновляет изменившиеся
     * и удаляет те, которых больше нет в выгрузке. Возвращает число удалённых.
     */
    suspend fun replaceAll(places: List<Place>): Int

    companion object {
        /** Пока нет фильтра по области карты, ограничиваем размер ответа. */
        const val DEFAULT_LIMIT = 200
    }
}

class PostgresPlacesRepository(
    private val database: Database,
) : PlacesRepository {

    override suspend fun getPlaces(category: Category?, limit: Int): List<Place> =
        suspendTransaction(database) {
            PlacesTable.selectAll()
                .where { if (category != null) PlacesTable.category eq category.apiName else Op.TRUE }
                .orderBy(PlacesTable.name to SortOrder.ASC)
                .limit(limit)
                .mapNotNull { it.toPlace() }
        }

    override suspend fun replaceAll(places: List<Place>): Int =
        suspendTransaction(database) {
            // Всё в одной транзакции: клиенты никогда не увидят «полуимпортированную» таблицу.
            val syncStartedAt = OffsetDateTime.now()

            PlacesTable.batchUpsert(places, PlacesTable.id) { place ->
                this[PlacesTable.id] = place.id
                this[PlacesTable.name] = place.name
                this[PlacesTable.category] = place.category.apiName
                this[PlacesTable.lat] = place.lat
                this[PlacesTable.lon] = place.lon
                this[PlacesTable.address] = place.address
                this[PlacesTable.updatedAt] = syncStartedAt
            }

            // Всё, что не обновилось в этом импорте, исчезло из OSM
            PlacesTable.deleteWhere { PlacesTable.updatedAt less syncStartedAt }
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
        )
    }
}
