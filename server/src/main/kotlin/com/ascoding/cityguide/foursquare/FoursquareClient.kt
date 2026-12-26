package com.ascoding.cityguide.foursquare

import com.ascoding.cityguide.model.BoundingBox
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.sql.DriverManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Строка из набора Foursquare Open Source Places, ещё не проверенная. */
data class FoursquareRow(
    val id: String,
    val name: String,
    /** Каждая — путь от общего к частному: «Dining and Drinking > Restaurant > Pizzeria». */
    val categories: List<String>,
    val lat: Double,
    val lon: Double,
    val address: String? = null,
    val phone: String? = null,
    val website: String? = null,
    val instagram: String? = null,
)

/**
 * Читает открытый набор Foursquare Open Source Places (лицензия Apache 2.0) с Hugging Face.
 * Набор закрыт входом: нужен бесплатный токен Hugging Face и согласие с условиями на странице набора.
 * DuckDB скачивает из Parquet-файлов только нужный прямоугольник.
 */
class FoursquareClient(private val token: String) {

    init {
        // Токен подставляется в SQL, поэтому пускаем только его обычные символы
        require(token.matches(Regex("""[A-Za-z0-9_-]+"""))) { "Неверный формат HF_TOKEN" }
    }

    /** Открытые места, которые Foursquare подтверждал за последние [MAX_AGE_YEARS] года. */
    suspend fun places(area: BoundingBox): List<FoursquareRow> = withContext(Dispatchers.IO) {
        val release = latestRelease()
        DriverManager.getConnection("jdbc:duckdb:").use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("INSTALL httpfs; LOAD httpfs")
                statement.execute("CREATE SECRET hf (TYPE huggingface, TOKEN '$token')")
                statement.executeQuery(
                    """
                    SELECT fsq_place_id AS id, name, array_to_string(fsq_category_labels, '|') AS categories,
                           latitude AS lat, longitude AS lon, address, tel AS phone, website, instagram
                    FROM read_parquet('$DATASET/release/dt=$release/places/parquet/*.parquet')
                    WHERE bbox.xmin BETWEEN ${area.minLon} AND ${area.maxLon}
                      AND bbox.ymin BETWEEN ${area.minLat} AND ${area.maxLat}
                      AND date_closed IS NULL
                      AND try_cast(date_refreshed AS DATE) >= current_date - INTERVAL $MAX_AGE_YEARS YEAR
                      -- Пользователи отметили место как закрытое, дубль или несуществующее
                      AND len(coalesce(unresolved_flags, [])) = 0
                      AND name IS NOT NULL AND len(fsq_category_labels) > 0
                    ORDER BY try_cast(date_refreshed AS DATE) DESC, fsq_place_id
                    """,
                ).use { rows ->
                    buildList {
                        while (rows.next()) {
                            add(
                                FoursquareRow(
                                    id = rows.getString("id"),
                                    name = rows.getString("name"),
                                    categories = rows.getString("categories").split('|'),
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

    /** Выпуски выходят раз в месяц, старые со временем удаляют: берём последний. */
    private fun latestRelease(): String {
        val request = HttpRequest.newBuilder(URI("$API/tree/main/release"))
            .header("Authorization", "Bearer $token")
            .GET()
            .build()
        val response = HttpClient.newHttpClient().use { it.send(request, HttpResponse.BodyHandlers.ofString()) }
        check(response.statusCode() == 200) {
            "Hugging Face ответил ${response.statusCode()}: проверьте HF_TOKEN и согласие с условиями набора"
        }
        return latestRelease(json.decodeFromString<List<TreeEntry>>(response.body()))
            ?: error("В наборе Foursquare нет выпусков")
    }

    @Serializable
    internal data class TreeEntry(val path: String)

    companion object {
        /** Токен Hugging Face из окружения; null — Foursquare не подключён. */
        fun fromEnv(): FoursquareClient? = System.getenv("HF_TOKEN")?.trim()?.takeIf(String::isNotEmpty)?.let(::FoursquareClient)

        private const val DATASET = "hf://datasets/foursquare/fsq-os-places"
        private const val API = "https://huggingface.co/api/datasets/foursquare/fsq-os-places"

        /** Старше этого Foursquare часто держит закрытые места открытыми. */
        private const val MAX_AGE_YEARS = 3

        private val json = Json { ignoreUnknownKeys = true }
        private val releasePath = Regex("""release/dt=(\d{4}-\d{2}-\d{2})""")

        internal fun latestRelease(entries: List<TreeEntry>): String? =
            entries.mapNotNull { releasePath.matchEntire(it.path)?.groupValues?.get(1) }.maxOrNull()
    }
}
