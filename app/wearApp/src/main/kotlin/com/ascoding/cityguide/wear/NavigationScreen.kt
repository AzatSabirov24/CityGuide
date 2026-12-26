package com.ascoding.cityguide.wear

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.ascoding.cityguide.feature.places.AttributionTextColor
import com.ascoding.cityguide.feature.places.CollapsingAttribution
import com.ascoding.cityguide.feature.places.RouteContent
import com.ascoding.cityguide.feature.places.RouteMap
import com.ascoding.cityguide.feature.places.RouteUiState
import com.ascoding.cityguide.feature.places.summary
import com.ascoding.cityguide.model.GeoPoint

@Composable
fun NavigationScreen(
    route: RouteUiState,
    onMove: (GeoPoint) -> Unit,
    onFollowingChanged: (Boolean) -> Unit,
    onRetry: () -> Unit,
    onFinish: () -> Unit,
) {
    var askFinish by rememberSaveable { mutableStateOf(false) }
    var wholeRoute by remember { mutableStateOf(false) }
    BackHandler { askFinish = true }

    // Время сверху закрыло бы карту
    ScreenScaffold(timeText = {}) {
        // В пути экран не гаснет: иначе карта остановится
        Box(Modifier.fillMaxSize().keepScreenOn()) {
            RouteMap(
                route = route,
                wholeRoute = wholeRoute,
                onMove = onMove,
                onFollowStopped = { onFollowingChanged(false) },
                modifier = Modifier.fillMaxSize(),
            )
            Status(route.content, onRetry, Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
            MapButton(
                onClick = { askFinish = true },
                // В тёмной теме часов цвет ошибки розовый
                color = Color(0xFFD32F2F),
                iconColor = Color.White,
                modifier = Modifier.align(Alignment.CenterStart),
            ) { Icon(CloseIcon, contentDescription = "Закончить маршрут") }
            if (route.content is RouteContent.Success) {
                MapButton(
                    onClick = {
                        wholeRoute = route.following
                        onFollowingChanged(!route.following)
                    },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    iconColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) {
                    if (route.following) {
                        Icon(RouteIcon, contentDescription = "Весь маршрут")
                    } else {
                        Icon(MyLocationIcon, contentDescription = "Следовать за мной")
                    }
                }
            }
            // Лицензия требует подпись, но её можно свернуть: через несколько секунд остаётся кнопка «i»
            CollapsingAttribution(
                buttonSize = 20.dp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            ) {
                Text(
                    text = "OpenFreeMap © OpenMapTiles\n© OpenStreetMap",
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    textAlign = TextAlign.Center,
                    color = AttributionTextColor,
                )
            }
        }
    }
    AlertDialog(
        visible = askFinish,
        onDismissRequest = { askFinish = false },
        title = { Text("Закончить маршрут?", textAlign = TextAlign.Center) },
        confirmButton = { AlertDialogDefaults.ConfirmButton(onClick = onFinish) },
    )
}

@Composable
private fun Status(content: RouteContent, onRetry: () -> Unit, modifier: Modifier) = Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier,
) {
    val label = Modifier
        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
        .padding(horizontal = 10.dp, vertical = 4.dp)
    when (content) {
        RouteContent.Loading -> CircularProgressIndicator(label.size(24.dp))
        is RouteContent.Success -> Text(
            // Круглый экран сверху узкий: «2 ч 35 мин · 10,4 км» в одну строку не помещается
            text = content.summary.replace(" · ", "\n"),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            modifier = label,
        )
        is RouteContent.Error -> {
            Text(
                text = content.message,
                style = MaterialTheme.typography.bodyExtraSmall,
                textAlign = TextAlign.Center,
                // Слева крестик
                modifier = Modifier.padding(start = 52.dp, end = 20.dp).then(label),
            )
            CompactButton(onClick = onRetry) { Text("Повторить") }
        }
    }
}

@Composable
private fun MapButton(
    onClick: () -> Unit,
    color: Color,
    iconColor: Color,
    modifier: Modifier,
    icon: @Composable () -> Unit,
) = FilledIconButton(
    onClick = onClick,
    colors = IconButtonDefaults.filledIconButtonColors(containerColor = color, contentColor = iconColor),
    modifier = modifier.padding(4.dp).size(44.dp),
) { icon() }
