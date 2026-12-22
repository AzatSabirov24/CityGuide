package com.ascoding.cityguide.feature.places.data

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Route
import com.ascoding.cityguide.model.TravelMode
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode

interface RoutesRepository {
    /** null, если дороги между точками нет. */
    suspend fun findRoute(from: GeoPoint, to: GeoPoint, mode: TravelMode): Route?
}

fun RoutesRepository(client: HttpClient): RoutesRepository = RemoteRoutesRepository(client)

internal class RemoteRoutesRepository(private val client: HttpClient) : RoutesRepository {
    override suspend fun findRoute(from: GeoPoint, to: GeoPoint, mode: TravelMode): Route? = try {
        client.get(ApiContract.ROUTE_PATH) {
            parameter(ApiContract.PARAM_FROM, from.toQueryValue())
            parameter(ApiContract.PARAM_TO, to.toQueryValue())
            parameter(ApiContract.PARAM_MODE, mode.apiName)
        }.body<Route>()
    } catch (e: ClientRequestException) {
        if (e.response.status == HttpStatusCode.NotFound) null else throw e
    }
}
