package com.ascoding.cityguide.feature.places

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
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
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.map.LocalMapState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Position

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
    userLocation: GeoPoint?,
    focusTarget: GeoPoint?,
    onFocused: (GeoPoint) -> Unit,
    onPlaceClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val markerColor = MaterialTheme.colorScheme.primary
    val selectedColor = MaterialTheme.colorScheme.error
    val placesData = remember(places) { points(places) }
    val selectedData = remember(selected) { points(listOfNotNull(selected)) }
    val userData = remember(userLocation) {
        GeoJsonData.Features(
            FeatureCollection(listOfNotNull(userLocation?.let { Feature(Point(it.toPosition()), null) })),
        )
    }

    val mapState = rememberMapState(
        baseStyle = BaseStyle.Uri(MAP_STYLE),
        initialCameraPosition = CameraPosition(center = Position(city.lon, city.lat), zoom = 12.0),
    ) {
        val map = checkNotNull(LocalMapState.current)
        val source = rememberGeoJsonSource(placesData) {
            cluster = true
            clusterMaxZoom = 14
        }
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
        CircleLayer(
            id = "user",
            source = rememberGeoJsonSource(userData),
            color = const(UserColor),
            radius = const(8.dp),
            strokeColor = const(Color.White),
            strokeWidth = const(3.dp),
        )
    }

    // Выбрали радиус — показываем его целиком
    LaunchedEffect(radiusKm, radiusCenter) {
        if (radiusKm != null && radiusCenter != null) {
            val area = boundsOf(GeoCircle(radiusCenter.point, radiusKm * 1000))
            mapState.animateCameraToBounds(BoundingBox(area.minLon, area.minLat, area.maxLon, area.maxLat))
        }
    }
    LaunchedEffect(selected) {
        if (selected != null) {
            mapState.animateCamera(
                CameraUpdate(
                    center = Position(selected.lon, selected.lat),
                    zoom = maxOf(mapState.cameraPosition.zoom, 16.0),
                ),
            )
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

    MaplibreMap(modifier = modifier, state = mapState)
}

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
