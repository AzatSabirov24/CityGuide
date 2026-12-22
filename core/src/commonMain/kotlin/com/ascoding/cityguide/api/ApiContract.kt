package com.ascoding.cityguide.api

/** Контракт HTTP API: пути и параметры, общие для сервера и клиента. */
object ApiContract {
    const val SERVER_PORT = 8080

    /** GET /cities?query=алм — список городов, необязательный поиск по названию. */
    const val CITIES_PATH = "/cities"
    const val PARAM_QUERY = "query"

    /** GET /places?cityId=almaty&category=cafe&bbox=minLon,minLat,maxLon,maxLat&near=lon,lat,radiusMeters&limit=200 */
    const val PLACES_PATH = "/places"
    const val PARAM_CITY_ID = "cityId"
    const val PARAM_CATEGORY = "category"
    const val PARAM_BBOX = "bbox"
    const val PARAM_NEAR = "near"
    const val PARAM_LIMIT = "limit"

    const val DEFAULT_PLACES_LIMIT = 200
    // ponytail: карта грузит категорию города целиком (в Бангкоке 4272 заведения);
    // станет больше — загружать по видимой области через bbox
    const val MAX_PLACES_LIMIT = 5000
}
