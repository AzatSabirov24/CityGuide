package com.ascoding.cityguide.overture

import com.ascoding.cityguide.model.BoundingBox
import java.sql.DriverManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Строка из набора Overture Places, ещё не проверенная. */
data class OvertureRow(
    val id: String,
    val name: String,
    /** От общего к частному: food_and_drink, restaurant, pizza_restaurant. */
    val taxonomy: List<String>,
    val lat: Double,
    val lon: Double,
    val address: String? = null,
    val phone: String? = null,
    val website: String? = null,
    val instagram: String? = null,
)

/**
 * Читает открытый набор Overture Places (в основном данные Meta и Foursquare).
 * Это Parquet-файлы в публичном S3: DuckDB скачивает из них только нужный прямоугольник.
 */
class OvertureClient {

    /** Самые надёжные места идут первыми. */
    suspend fun places(area: BoundingBox): List<OvertureRow> = withContext(Dispatchers.IO) {
        DriverManager.getConnection("jdbc:duckdb:").use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("INSTALL httpfs; LOAD httpfs; SET s3_region = 'us-west-2'")
                // Старые выпуски удаляют через пару месяцев, поэтому всегда берём последний
                val release = statement.executeQuery("SELECT content->>'latest' FROM read_text('$CATALOG_URL')")
                    .use { it.next(); it.getString(1) }
                check(release.matches(Regex("""[\d.-]+"""))) { "Неожиданный выпуск Overture: $release" }

                statement.executeQuery(
                    """
                    SELECT id, names.primary AS name, array_to_string(taxonomy.hierarchy, ',') AS taxonomy,
                           bbox.ymin AS lat, bbox.xmin AS lon,
                           addresses[1].freeform AS address, phones[1] AS phone, websites[1] AS website,
                           list_filter(socials, lambda s: contains(s, 'instagram.com/'))[1] AS instagram
                    FROM read_parquet('s3://overturemaps-us-west-2/release/$release/theme=places/type=place/*')
                    WHERE bbox.xmin BETWEEN ${area.minLon} AND ${area.maxLon}
                      AND bbox.ymin BETWEEN ${area.minLat} AND ${area.maxLat}
                      AND confidence >= $MIN_CONFIDENCE
                      AND coalesce(operating_status, 'open') = 'open'
                      AND names.primary IS NOT NULL AND taxonomy.hierarchy IS NOT NULL
                    ORDER BY confidence DESC, id
                    """,
                ).use { rows ->
                    buildList {
                        while (rows.next()) {
                            add(
                                OvertureRow(
                                    id = rows.getString("id"),
                                    name = rows.getString("name"),
                                    taxonomy = rows.getString("taxonomy").split(','),
                                    lat = rows.getDouble("lat"),
                                    lon = rows.getDouble("lon"),
                                    address = rows.getString("address"),
                                    phone = rows.getString("phone"),
                                    website = rows.getString("website"),
                                    instagram = rows.getString("instagram"),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val CATALOG_URL = "https://stac.overturemaps.org/catalog.json"

        /** Уверенность Overture, что место существует. Выше — меньше закрытых мест, но и меньше настоящих. */
        const val MIN_CONFIDENCE = 0.5
    }
}
