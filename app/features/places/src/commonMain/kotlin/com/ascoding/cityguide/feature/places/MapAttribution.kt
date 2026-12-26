package com.ascoding.cityguide.feature.places

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.maplibre.compose.map.MapState
import org.maplibre.compose.overlay.AttributionDefaults
import org.maplibre.compose.overlay.AttributionLinks
import org.maplibre.compose.overlay.DisappearingCompassButton
import org.maplibre.compose.overlay.DisappearingScaleBar
import org.maplibre.compose.overlay.LocalViewportInsets
import org.maplibre.compose.overlay.MapOverlay
import org.maplibre.compose.overlay.MaplibreLogo
import org.maplibre.compose.overlay.attributions

/**
 * Подпись источников карты. Лицензия OpenStreetMap требует её показать, но разрешает свернуть
 * через несколько секунд: дальше остаётся кнопка «i», по которой подпись открывается снова.
 */
@Composable
fun CollapsingAttribution(
    modifier: Modifier = Modifier,
    buttonSize: Dp = 32.dp,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(ShownFor)
        expanded = false
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(buttonSize / 2))
            .background(AttributionDefaults.ContainerColor),
    ) {
        AnimatedVisibility(expanded, enter = expandHorizontally(), exit = shrinkHorizontally()) {
            Box(Modifier.padding(start = buttonSize / 3, top = 4.dp, bottom = 4.dp)) { content() }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .clickable(role = Role.Button) { expanded = !expanded }
                .semantics { contentDescription = if (expanded) "Скрыть источники карты" else "Источники карты" },
        ) {
            BasicText(
                text = "i",
                style = TextStyle(
                    color = AttributionDefaults.ContentColor,
                    fontSize = (buttonSize.value * 0.5f).sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

/** Столько подпись видна при открытии карты. */
private val ShownFor = 5.seconds

/** Как стандартные элементы MapLibre, но подпись сворачивается сама. */
internal fun mapOverlay(mapState: MapState) = MapOverlay {
    val attributions by remember(mapState.style) { derivedStateOf { mapState.style.attributions() } }
    Box(
        Modifier
            .fillMaxSize()
            .padding(LocalViewportInsets.current)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(MapOverlay.Spacing),
    ) {
        DisappearingScaleBar(
            metersPerDp = { mapState.viewport?.metersPerDpAtCenter ?: 0.0 },
            zoom = { mapState.cameraPosition.zoom },
            modifier = Modifier.align(Alignment.TopStart),
        )
        DisappearingCompassButton(modifier = Modifier.align(Alignment.TopEnd))
        MaplibreLogo(Modifier.align(Alignment.BottomStart))
        if (attributions.isNotEmpty()) {
            CollapsingAttribution(Modifier.align(Alignment.BottomEnd)) {
                AttributionLinks(attributions, textStyle = AttributionDefaults.ContentTextStyle)
            }
        }
    }
}

/** Цвет текста подписи: виден и на светлой, и на тёмной карте на её полупрозрачной подложке. */
val AttributionTextColor: Color = AttributionDefaults.ContentColor
