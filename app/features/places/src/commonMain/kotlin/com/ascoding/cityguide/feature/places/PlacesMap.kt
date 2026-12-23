package com.ascoding.cityguide.feature.places

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ascoding.cityguide.feature.places.location.userBearing
import com.ascoding.cityguide.model.BoundingBox as VisibleArea
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.camera.CameraMoveReason
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.expressions.dsl.asString
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.convertToString
import org.maplibre.compose.expressions.dsl.feature
import org.maplibre.compose.expressions.dsl.format
import org.maplibre.compose.expressions.dsl.not
import org.maplibre.compose.expressions.dsl.span
import org.maplibre.compose.expressions.dsl.textOffset
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.expressions.value.SymbolAnchor
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.layers.LocationIndicatorDefaults
import org.maplibre.compose.layers.LocationIndicatorLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.location.LocationState
import org.maplibre.compose.map.LocalMapState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.DpPadding
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.LineString
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Position
import org.maplibre.spatialk.units.Bearing
import org.maplibre.spatialk.units.extensions.degrees
import org.maplibre.spatialk.units.extensions.inDegrees

/** Есть ли карта на платформе; если нет, экран показывает список. */
internal expect val isMapSupported: Boolean

/** Бесплатные векторные карты на данных OSM, без ключа API. */
private const val MAP_STYLE = "https://tiles.openfreemap.org/styles/liberty"

/** Сервер стиля отдаёт только шрифты Noto Sans. */
private val mapFont = listOf("Noto Sans Regular")

@Composable
internal fun PlacesMap(
    city: City,
    places: List<Place>,
    selected: Place?,
    radiusKm: Int?,
    radiusCenter: RadiusCenter?,
    /** Показываем, пока [location] ещё ничего не прислал. */
    userLocation: GeoPoint?,
    location: LocationState?,
    /** Вести карту за пользователем и поворачивать по его направлению. */
    following: Boolean,
    /** Карту сдвинули пальцем. */
    onFollowStopped: () -> Unit,
    focusTarget: GeoPoint?,
    onFocused: (GeoPoint) -> Unit,
    /** Один раз показать все [places]: это найденное по запросу. */
    showResults: Boolean,
    onResultsShown: () -> Unit,
    /** Карта остановилась и показывает эту область. */
    onAreaVisible: (VisibleArea) -> Unit,
    routeContent: RouteContent.Success?,
    /** Края карты под нашими чипсами и системными панелями. */
    covered: PaddingValues,
    onPlaceClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val markerColor = MaterialTheme.colorScheme.primary
    val selectedColor = MaterialTheme.colorScheme.error
    val placesData = remember(places) { points(places) }
    val selectedData = remember(selected) { points(listOfNotNull(selected)) }
    val route = routeContent?.route
    val remaining = routeContent?.remaining
    val routeData = remember(remaining) {
        // Линии нужны хотя бы две точки
        val line = remaining?.points?.takeIf { it.size >= 2 }?.let { points -> LineString(points.map { it.toPosition() }) }
        GeoJsonData.Features(FeatureCollection(listOfNotNull(line?.let { Feature(it, null) })))
    }
    var mapHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current

    val mapState = rememberMapState(
        baseStyle = BaseStyle.Uri(MAP_STYLE),
        initialCameraPosition = CameraPosition(center = Position(city.lon, city.lat), zoom = 12.0),
    ) {
        val map = checkNotNull(LocalMapState.current)
        val source = rememberGeoJsonSource(placesData) {
            cluster = true
            clusterMaxZoom = 14
        }
        LineLayer(
            id = "route",
            source = rememberGeoJsonSource(routeData),
            color = const(UserColor),
            width = const(5.dp),
            cap = const(LineCap.Round),
            join = const(LineJoin.Round),
        )
        CircleLayer(
            id = "clusters",
            source = source,
            filter = feature.has("point_count"),
            color = const(markerColor),
            radius = const(18.dp),
            strokeColor = const(Color.White),
            strokeWidth = const(2.dp),
            onClick = { features ->
                (features.first().geometry as? Point)?.let { cluster ->
                    scope.launch {
                        map.animateCamera(
                            CameraUpdate(center = cluster.coordinates, zoom = map.cameraPosition.zoom + 2),
                        )
                    }
                }
                ClickResult.Consume
            },
        )
        SymbolLayer(
            id = "cluster-counts",
            source = source,
            filter = feature.has("point_count"),
            // В браузере это число, а на телефонах строка — поэтому именно преобразование
            textField = format(span(feature["point_count_abbreviated"].convertToString())),
            textFont = const(mapFont),
            textSize = const(0.8.em),
            textColor = const(Color.White),
            textAllowOverlap = const(true),
        )
        CircleLayer(
            id = "places",
            source = source,
            filter = !feature.has("point_count"),
            color = const(markerColor),
            radius = const(7.dp),
            strokeColor = const(Color.White),
            strokeWidth = const(2.dp),
            // Точка маленькая: увеличиваем область нажатия до размера пальца
            hitPadding = 16.dp,
            onClick = { features ->
                features.first().properties?.get(ID)?.jsonPrimitive?.content?.let(onPlaceClick)
                ClickResult.Consume
            },
        )
        SymbolLayer(
            id = "place-names",
            source = source,
            minZoom = 15f,
            filter = !feature.has("point_count"),
            textField = format(span(feature[NAME].asString())),
            textFont = const(mapFont),
            textSize = const(0.75.em),
            textAnchor = const(SymbolAnchor.Top),
            textOffset = textOffset(0.em, 0.9.em),
            textHaloColor = const(Color.White),
            textHaloWidth = const(1.dp),
        )
        CircleLayer(
            id = "selected",
            source = rememberGeoJsonSource(selectedData),
            color = const(selectedColor),
            radius = const(10.dp),
            strokeColor = const(Color.White),
            strokeWidth = const(3.dp),
        )
        LocationIndicatorLayer(
            id = "user",
            location = location?.lastLocation?.position ?: userLocation?.toPosition(),
            bearing = location?.userBearing,
            accuracyRadius = location?.lastLocation?.horizontalAccuracy,
            // Не настоящая погрешность, а луч, по которому направление видно издалека
            bearingAccuracy = 30.degrees,
            bearingAccuracyColor = const(UserColor.copy(alpha = 0.5f)),
            accuracyRadiusColor = UserColor.copy(alpha = 0.12f),
            accuracyRadiusBorderColor = UserColor.copy(alpha = 0.3f),
            topImage = LocationIndicatorDefaults.topImage(color = UserColor),
            bearingImage = LocationIndicatorDefaults.bearingImage(color = UserColor),
        )
    }

    LaunchedEffect(mapState) {
        snapshotFlow { mapState.viewport?.visibleBounds.takeIf { !mapState.isCameraMoving } }
            .collectLatest { bounds ->
                if (bounds == null) return@collectLatest
                // Карту часто двигают несколькими жестами подряд
                delay(AREA_DELAY)
                onAreaVisible(
                    VisibleArea(
                        minLon = bounds.west.coerceIn(-180.0, 180.0),
                        minLat = bounds.south.coerceIn(-90.0, 90.0),
                        maxLon = bounds.east.coerceIn(-180.0, 180.0),
                        maxLat = bounds.north.coerceIn(-90.0, 90.0),
                    ),
                )
            }
    }

    // Выбрали радиус — показываем его целиком
    LaunchedEffect(radiusKm, radiusCenter) {
        if (radiusKm != null && radiusCenter != null && route == null) {
            val area = boundsOf(GeoCircle(radiusCenter.point, radiusKm * 1000))
            mapState.animateCameraToBounds(BoundingBox(area.minLon, area.minLat, area.maxLon, area.maxLat))
        }
    }
    LaunchedEffect(selected) {
        if (selected != null && route == null) {
            mapState.animateCamera(
                CameraUpdate(
                    center = Position(selected.lon, selected.lat),
                    zoom = maxOf(mapState.cameraPosition.zoom, 16.0),
                ),
            )
        }
    }

    LaunchedEffect(showResults) {
        if (showResults && places.isNotEmpty()) {
            try {
                mapState.animateCameraToBounds(
                    BoundingBox(
                        // Запас: у единственного места область иначе была бы точкой
                        places.minOf { it.lon } - RESULTS_MARGIN,
                        places.minOf { it.lat } - RESULTS_MARGIN,
                        places.maxOf { it.lon } + RESULTS_MARGIN,
                        places.maxOf { it.lat } + RESULTS_MARGIN,
                    ),
                )
            } finally {
                onResultsShown()
            }
        }
    }
    LaunchedEffect(route) {
        val visibleHeight = mapHeight - covered.calculateTopPadding() - covered.calculateBottomPadding()
        val points = route?.points?.takeIf { it.isNotEmpty() && !following } ?: return@LaunchedEffect
        mapState.animateCameraToBounds(
            BoundingBox(points.minOf { it.lon }, points.minOf { it.lat }, points.maxOf { it.lon }, points.maxOf { it.lat }),
            // Снизу карту закрывает карточка маршрута; на низком экране ей отдаём не больше половины
            CameraFit(
                fitPadding = DpPadding(left = 40.dp, top = 40.dp, right = 40.dp, bottom = minOf(340.dp, visibleHeight / 2)),
            ),
        )
    }
    val currentOnFollowStopped by rememberUpdatedState(onFollowStopped)
    var rotated by remember { mutableStateOf(false) }
    LaunchedEffect(following) {
        if (!following || location == null) return@LaunchedEffect
        rotated = true
        mapState.stopCameraMovement()
        launch {
            snapshotFlow { mapState.isCameraMoving && mapState.cameraMoveReason == CameraMoveReason.Gesture }.first { it }
            currentOnFollowStopped()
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
    // Маршрут закрыли — возвращаем север наверх
    LaunchedEffect(route == null) {
        if (route == null && rotated) {
            rotated = false
            mapState.animateCamera(CameraUpdate(bearing = 0.0))
        }
    }
    LaunchedEffect(focusTarget) {
        if (focusTarget != null) {
            try {
                mapState.animateCamera(
                    CameraUpdate(
                        center = focusTarget.toPosition(),
                        zoom = maxOf(mapState.cameraPosition.zoom, 15.0),
                    ),
                )
            } finally {
                // И при прерванной анимации: иначе карта прыгнет сюда ещё раз при возврате на экран
                onFocused(focusTarget)
            }
        }
    }

    MaplibreMap(
        modifier = modifier.onSizeChanged { mapHeight = with(density) { it.height.toDp() } },
        state = mapState,
        viewportInsets = covered,
    )
}

/** Около 300 м, в градусах. */
private const val RESULTS_MARGIN = 0.003
private const val FOLLOW_ZOOM = 17.0
private val AREA_DELAY = 300.milliseconds
private const val ID = "id"
private const val NAME = "name"
private val UserColor = Color(0xFF1A73E8)

private fun GeoPoint.toPosition() = Position(lon, lat)

private fun points(places: List<Place>) = GeoJsonData.Features(
    FeatureCollection(
        places.map {
            Feature(
                geometry = Point(Position(it.lon, it.lat)),
                properties = JsonObject(mapOf(ID to JsonPrimitive(it.id), NAME to JsonPrimitive(it.name))),
            )
        },
    ),
)
