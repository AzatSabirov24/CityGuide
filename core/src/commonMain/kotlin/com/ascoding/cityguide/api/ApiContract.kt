package com.ascoding.cityguide.api

/** Контракт HTTP API: пути и параметры, общие для сервера и клиента. */
object ApiContract {
    const val SERVER_PORT = 8080

    /** GET /cities?query=алм — список городов, необязательный поиск по названию. */
    const val CITIES_PATH = "/cities"
    const val PARAM_QUERY = "query"

    /** GET /cities/search?query=стамбул — города всего мира. Только по явному запросу, не при наборе текста. */
    const val CITY_SEARCH_PATH = "/cities/search"

    /**
     * POST /cities/{id} — загрузить на сервер город, найденный через [CITY_SEARCH_PATH].
     * 202, пока город загружается: запрос нужно повторять, пока не придёт 200 с городом.
     * 503, если в очереди слишком много городов.
     */
    fun cityPath(id: String) = "$CITIES_PATH/$id"

    /** GET /places?cityId=almaty&category=cafe&query=больница&bbox=minLon,minLat,maxLon,maxLat&near=lon,lat,radiusMeters&limit=200 */
    const val PLACES_PATH = "/places"
    const val PARAM_CITY_ID = "cityId"
    /** Одна или несколько через запятую: `cafe,food`. */
    const val PARAM_CATEGORY = "category"
    /** [PARAM_QUERY] ищет по названию, виду места («больница»), кухне («пицца») и адресу («Абая 10»). */
    const val MAX_QUERY_LENGTH = 100
    const val PARAM_BBOX = "bbox"
    const val PARAM_NEAR = "near"
    const val PARAM_LIMIT = "limit"

    const val DEFAULT_PLACES_LIMIT = 200
    const val MAX_PLACES_LIMIT = 5000

    /** GET /places/google?id=node/123 — ID этого места в Google текстом; 204, если его там нет. */
    const val GOOGLE_PLACE_PATH = "/places/google"
    const val PARAM_ID = "id"

    /** GET /places/building?at=lon,lat — здание в этой точке с адресом; 502, если сервис адресов не ответил. */
    const val BUILDING_PATH = "/places/building"
    const val PARAM_AT = "at"

    /** GET /route?from=lon,lat&to=lon,lat&mode=foot — маршрут; 404, если его нет. */
    const val ROUTE_PATH = "/route"
    const val PARAM_FROM = "from"
    const val PARAM_TO = "to"
    const val PARAM_MODE = "mode"

    /** По прямой. Маршруты нужны внутри города, а не между странами. */
    const val MAX_ROUTE_METERS = 100_000

    /** POST /translate?from=ru&to=en — текст в теле, перевод в ответе; 503, если нет ключа или исчерпан лимит. */
    const val TRANSLATE_PATH = "/translate"
    const val MAX_TRANSLATE_LENGTH = 1000
}
