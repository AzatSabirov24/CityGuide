package com.ascoding.cityguide.db

import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.DoubleColumnType
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.IntegerColumnType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.QueryBuilder
import org.jetbrains.exposed.v1.core.TextColumnType
import org.jetbrains.exposed.v1.core.Table

/*
 * Условия на SQL, которых нет в Exposed: функции PostGIS и unaccent.
 * Значения передаются через registerArgument, то есть как параметры
 * подготовленного запроса, а не склейкой строк (защита от SQL-инъекций).
 */

/**
 * `location && ST_MakeEnvelope(...)::geography` — быстрый предварительный фильтр по GiST-индексу.
 *
 * Важно: && сравнивает только габаритные прямоугольники с небольшим запасом
 * и пропускает точки рядом с границей. Поэтому его нужно дополнять точной проверкой
 * координат (см. PostgresPlacesRepository): индекс отбрасывает почти всё лишнее,
 * а точная проверка выполняется уже над небольшим набором строк.
 */
class GeographyBboxPrefilter(
    private val table: Table,
    private val geographyColumn: String,
    private val bbox: BoundingBox,
) : Op<Boolean>() {
    override fun toQueryBuilder(queryBuilder: QueryBuilder) = queryBuilder {
        append("${table.tableName}.$geographyColumn && ST_MakeEnvelope(")
        listOf(bbox.minLon, bbox.minLat, bbox.maxLon, bbox.maxLat).forEachIndexed { index, value ->
            if (index > 0) append(", ")
            registerArgument(DoubleColumnType(), value)
        }
        append(", 4326)::geography")
    }
}

/** `ST_DWithin(location, точка, метры)` — точная проверка радиуса, сама использует GiST-индекс. */
class GeographyWithin(
    private val table: Table,
    private val geographyColumn: String,
    private val circle: GeoCircle,
) : Op<Boolean>() {
    override fun toQueryBuilder(queryBuilder: QueryBuilder) = queryBuilder {
        append("ST_DWithin(${table.tableName}.$geographyColumn, ")
        appendPoint(circle.center)
        append(", ")
        registerArgument(IntegerColumnType(), circle.radiusMeters)
        append(")")
    }
}

/** Расстояние до точки в метрах, для сортировки. */
class GeographyDistance(
    private val table: Table,
    private val geographyColumn: String,
    private val point: GeoPoint,
) : Expression<Double>() {
    override fun toQueryBuilder(queryBuilder: QueryBuilder) = queryBuilder {
        append("ST_Distance(${table.tableName}.$geographyColumn, ")
        appendPoint(point)
        append(")")
    }
}

private fun QueryBuilder.appendPoint(point: GeoPoint) {
    append("ST_SetSRID(ST_MakePoint(")
    registerArgument(DoubleColumnType(), point.lon)
    append(", ")
    registerArgument(DoubleColumnType(), point.lat)
    append("), 4326)::geography")
}

/**
 * Поиск подстроки без учёта регистра и диакритики хотя бы в одной из колонок:
 * `unaccent(name) ILIKE unaccent('%ha noi%') OR ...`
 */
class UnaccentContains(
    private val columns: List<Column<out String?>>,
    query: String,
) : Op<Boolean>() {
    // % и _ в запросе пользователя — обычные символы, а не шаблоны LIKE
    private val pattern = "%" + query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

    override fun toQueryBuilder(queryBuilder: QueryBuilder) = queryBuilder {
        append("(")
        columns.forEachIndexed { index, column ->
            if (index > 0) append(" OR ")
            append("unaccent(")
            append(column)
            append(") ILIKE unaccent(")
            registerArgument(TextColumnType(), pattern)
            append(")")
        }
        append(")")
    }
}
