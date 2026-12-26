package com.ascoding.cityguide.feature.places

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ascoding.cityguide.model.BoundingBox as VisibleArea
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.maplibre.compose.camera.CameraFit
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
import org.maplibre.compose.expressions.value.SymbolAnchor
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.location.LocationState
import org.maplibre.compose.map.LocalMapState
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.overlay.include
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.DpPadding
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Position

/** Есть ли карта на платформе; если нет, экран показывает список. */
internal expect val isMapSupported: Boolean

/** Бесплатные векторные карты на данных OSM, без ключа API. */
internal enum class MapStyle(
    name: String,
    /** Слои зданий. Только те, что есть в стиле: из-за лишнего браузер не нашёл бы ни одного здания. */
    val buildingLayers: Set<String>,
    /** Маршрут и точка пользователя. */
    val userColor: Color,
) {
    /** Здания плоские издалека и объёмные вблизи. */
    LIGHT("liberty", setOf("building", "building-3d"), Color(0xFF1A73E8)),

    /** Не «dark»: там названия улиц почти не видны. */
    DARK("fiord", setOf("building"), Color(0xFF8AB4F8)),
    ;

    val base: BaseStyle = BaseStyle.Uri("https://tiles.openfreemap.org/styles/$name")
}

/** Сервер стиля отдаёт только шрифты Noto Sans. */
private val mapFont = listOf("Noto Sans Regular")

@Composable
internal fun PlacesMap(
    city: City,
    places: List<Place>,
    selected: Place?,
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
    /** Нажали на карту мимо мест, в том числе на здание. */
    onMapClick: () -> Unit,
    onBuildingClick: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val style = if (isSystemInDarkTheme()) MapStyle.DARK else MapStyle.LIGHT
    val colors = MaterialTheme.colorScheme
    val placesData = remember(places) { points(places) }
    val route = routeContent?.route
    var mapHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current

    val mapState = rememberMapState(
        baseStyle = style.base,
        initialCameraPosition = CameraPosition(center = Position(city.lon, city.lat), zoom = 12.0),
    ) {
        val map = checkNotNull(LocalMapState.current)
        val source = rememberGeoJsonSource(placesData) {
            cluster = true
            clusterMaxZoom = 14
        }
        RouteLayer(routeContent?.remaining, style.userColor)
        CircleLayer(
            id = "clusters",
            source = source,
            filter = feature.has("point_count"),
            color = const(colors.primary),
            radius = const(18.dp),
            strokeColor = const(colors.surface),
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
            textColor = const(colors.onPrimary),
            textAllowOverlap = const(true),
        )
        CircleLayer(
            id = "places",
            source = source,
            filter = !feature.has("point_count"),
            color = const(colors.primary),
            radius = const(7.dp),
            strokeColor = const(colors.surface),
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
            textColor = const(colors.onSurface),
            textHaloColor = const(colors.surface),
            textHaloWidth = const(1.dp),
        )
        SelectedPlaceLayer(selected)
        UserLayer(location, userLocation, style.userColor)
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
    FollowUserEffect(mapState, location, following, onFollowStopped)
    var rotated by remember { mutableStateOf(false) }
    LaunchedEffect(following) { if (following) rotated = true }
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

    val attributionOverlay = remember(mapState) { mapOverlay(mapState) }
    MaplibreMap(
        modifier = modifier.onSizeChanged { mapHeight = with(density) { it.height.toDp() } },
        state = mapState,
        viewportInsets = covered,
        overlay = { include(attributionOverlay) },
        interactions = MapInteractions {
            callbacks {
                click {
                    // Места и группы забирают свои нажатия раньше
                    onUnhandled { event ->
                        onMapClick()
                        scope.launch { mapState.findBuilding(event.screenOffset, style.buildingLayers)?.let(onBuildingClick) }
                        ClickResult.Consume
                    }
                }
            }
        },
    )
}

/** Точка на здании под пальцем или совсем рядом: дома узкие, а промежутки между ними ещё уже. */
private suspend fun MapState.findBuilding(tap: DpOffset, buildingLayers: Set<String>): GeoPoint? {
    val steps = listOf(0.dp, -BUILDING_HIT_PADDING, BUILDING_HIT_PADDING)
    val hit = steps.flatMap { x -> steps.map { y -> DpOffset(tap.x + x, tap.y + y) } }
        .firstOrNull { queryRenderedFeatures(it, buildingLayers).isNotEmpty() } ?: return null
    // Адрес спрашиваем для точки на самом здании, иначе он оказался бы «рядом»
    val position = viewport?.positionFromScreenLocation(hit)?.takeIf { it.longitude in -180.0..180.0 }
    return position?.let { GeoPoint(lat = it.latitude, lon = it.longitude) }
}

private val BUILDING_HIT_PADDING = 8.dp

/** Около 300 м, в градусах. */
private const val RESULTS_MARGIN = 0.003
private val AREA_DELAY = 300.milliseconds
private const val ID = "id"
private const val NAME = "name"

internal fun GeoPoint.toPosition() = Position(lon, lat)

internal fun points(places: List<Place>) = GeoJsonData.Features(
    FeatureCollection(
        places.map {
            Feature(
                geometry = Point(Position(it.lon, it.lat)),
                properties = JsonObject(mapOf(ID to JsonPrimitive(it.id), NAME to JsonPrimitive(it.name))),
            )
        },
    ),
)
