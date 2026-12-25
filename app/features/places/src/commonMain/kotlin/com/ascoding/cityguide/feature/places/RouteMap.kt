package com.ascoding.cityguide.feature.places

import androidx.compose.foundation.focusable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.unit.dp
import com.ascoding.cityguide.feature.places.location.userBearing
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.model.Route
import kotlin.math.pow
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.camera.CameraMoveReason
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.layers.LocationIndicatorDefaults
import org.maplibre.compose.layers.LocationIndicatorLayer
import org.maplibre.compose.location.HeadingRequest
import org.maplibre.compose.location.LocationRequest
import org.maplibre.compose.location.LocationState
import org.maplibre.compose.location.rememberDefaultHeadingProvider
import org.maplibre.compose.location.rememberLocationState
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.util.DpPadding
import org.maplibre.compose.util.MaplibreComposable
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.LineString
import org.maplibre.spatialk.geojson.Position
import org.maplibre.spatialk.units.Bearing
import org.maplibre.spatialk.units.extensions.degrees
import org.maplibre.spatialk.units.extensions.inDegrees
import org.maplibre.spatialk.units.extensions.meters

/**
 * Карта одного маршрута для часов: без мест вокруг и элементов по углам, которых не видно на круглом экране.
 * Подпись OpenStreetMap рисует вызывающий: по лицензии она обязательна.
 */
@Composable
fun RouteMap(
    route: RouteUiState,
    /** Показать весь маршрут; действует, пока карта не следует за пользователем. */
    wholeRoute: Boolean,
    onMove: (GeoPoint) -> Unit,
    onFollowStopped: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val location = rememberLocationState(
        request = LocationRequest { minimumDistance = 0.meters },
        headingProvider = rememberDefaultHeadingProvider(),
        headingRequest = HeadingRequest { minimumInterval = 200.milliseconds },
    )
    val currentOnMove by rememberUpdatedState(onMove)
    LaunchedEffect(location) {
        snapshotFlow { location.lastLocation?.position }.filterNotNull().collect {
            currentOnMove(GeoPoint(lat = it.latitude, lon = it.longitude))
        }
    }

    val remaining = (route.content as? RouteContent.Success)?.remaining
    // Интерфейс часов всегда тёмный
    val style = MapStyle.DARK
    val mapState = rememberMapState(
        baseStyle = style.base,
        initialCameraPosition = CameraPosition(center = Position(route.place.lon, route.place.lat), zoom = 15.0),
    ) {
        RouteLayer(remaining, style.userColor)
        SelectedPlaceLayer(route.place)
        UserLayer(location, fallback = null, style.userColor)
    }
    FollowUserEffect(mapState, location, route.following, onFollowStopped)
    val currentRemaining by rememberUpdatedState(remaining)
    LaunchedEffect(wholeRoute, route.following) {
        val points = currentRemaining?.points.orEmpty()
        if (!wholeRoute || route.following || points.isEmpty()) return@LaunchedEffect
        mapState.animateCameraToBounds(
            BoundingBox(points.minOf { it.lon }, points.minOf { it.lat }, points.maxOf { it.lon }, points.maxOf { it.lat }),
            CameraFit(fitPadding = DpPadding(left = 48.dp, top = 48.dp, right = 48.dp, bottom = 36.dp)),
        )
    }

    // Колёсико часов меняет масштаб; события приходят только элементу в фокусе
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    MaplibreMap(
        modifier = modifier
            .onRotaryScrollEvent {
                mapState.scaleBy(2.0.pow(-it.verticalScrollPixels.toDouble() / ROTARY_PIXELS_PER_ZOOM))
                true
            }
            .focusRequester(focus)
            .focusable(),
        state = mapState,
        overlay = {},
    )
}

/** Сколько ещё идти. */
@Composable
@MaplibreComposable
internal fun RouteLayer(remaining: Route?, color: Color) {
    val data = remember(remaining) {
        // Линии нужны хотя бы две точки
        val line = remaining?.points?.takeIf { it.size >= 2 }?.let { points -> LineString(points.map { it.toPosition() }) }
        GeoJsonData.Features(FeatureCollection(listOfNotNull(line?.let { Feature(it, null) })))
    }
    LineLayer(
        id = "route",
        source = rememberGeoJsonSource(data),
        color = const(color),
        width = const(5.dp),
        cap = const(LineCap.Round),
        join = const(LineJoin.Round),
    )
}

@Composable
@MaplibreComposable
internal fun SelectedPlaceLayer(place: Place?) {
    val data = remember(place) { points(listOfNotNull(place)) }
    CircleLayer(
        id = "selected",
        source = rememberGeoJsonSource(data),
        color = const(MaterialTheme.colorScheme.error),
        radius = const(10.dp),
        strokeColor = const(MaterialTheme.colorScheme.surface),
        strokeWidth = const(3.dp),
    )
}

/** [fallback] показываем, пока [location] ещё ничего не прислал. */
@Composable
@MaplibreComposable
internal fun UserLayer(location: LocationState?, fallback: GeoPoint?, color: Color) {
    LocationIndicatorLayer(
        id = "user",
        location = location?.lastLocation?.position ?: fallback?.toPosition(),
        bearing = location?.userBearing,
        accuracyRadius = location?.lastLocation?.horizontalAccuracy,
        // Не настоящая погрешность, а луч, по которому направление видно издалека
        bearingAccuracy = 30.degrees,
        bearingAccuracyColor = const(color.copy(alpha = 0.5f)),
        accuracyRadiusColor = color.copy(alpha = 0.12f),
        accuracyRadiusBorderColor = color.copy(alpha = 0.3f),
        topImage = LocationIndicatorDefaults.topImage(color = color),
        bearingImage = LocationIndicatorDefaults.bearingImage(color = color),
    )
}

/** Ведёт карту за пользователем и поворачивает по его направлению, пока её не сдвинут пальцем. */
@Composable
internal fun FollowUserEffect(
    mapState: MapState,
    location: LocationState?,
    following: Boolean,
    onStopped: () -> Unit,
) {
    val currentOnStopped by rememberUpdatedState(onStopped)
    LaunchedEffect(following) {
        if (!following || location == null) return@LaunchedEffect
        mapState.stopCameraMovement()
        launch {
            snapshotFlow { mapState.isCameraMoving && mapState.cameraMoveReason == CameraMoveReason.Gesture }.first { it }
            currentOnStopped()
        }
        // Масштаб задаём один раз, дальше только двигаем и поворачиваем
        var zoom: Double? = FOLLOW_ZOOM
        snapshotFlow { location.lastLocation?.position to location.userBearing }.collect { (position, bearing) ->
            if (position == null) return@collect
            try {
                mapState.animateCamera(
                    CameraUpdate(center = position, zoom = zoom, bearing = bearing?.let { (it - Bearing.North).inDegrees }),
                )
                zoom = null
            } catch (_: CancellationException) {
                // Анимацию прервал жест: слежение остановит код выше. А если отменили нас самих — выходим
                currentCoroutineContext().ensureActive()
            }
        }
    }
}

private const val FOLLOW_ZOOM = 17.0
private const val ROTARY_PIXELS_PER_ZOOM = 200
