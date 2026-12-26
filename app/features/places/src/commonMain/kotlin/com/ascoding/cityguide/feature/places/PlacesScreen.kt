package com.ascoding.cityguide.feature.places

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedAssistChip
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ElevatedFilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.ascoding.cityguide.feature.places.location.rememberLocationRequester
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.model.TravelMode
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.filterNotNull
import org.maplibre.compose.location.HeadingRequest
import org.maplibre.compose.location.LocationRequest
import org.maplibre.compose.location.LocationState
import org.maplibre.compose.location.rememberDefaultHeadingProvider
import org.maplibre.compose.location.rememberLocationState
import org.maplibre.spatialk.units.extensions.meters

/** Точка входа экрана: подписывается на состояние ViewModel. */
@Composable
internal fun PlacesRoute(
    city: City,
    onChangeCity: () -> Unit,
    onOpenDetails: (Place) -> Unit,
    onOpenProfile: () -> Unit,
    routeTo: Place?,
    onRouteHandled: () -> Unit,
    viewModel: PlacesViewModel,
    routeViewModel: RouteViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val route by routeViewModel.state.collectAsStateWithLifecycle()
    // Работает, только пока карта на экране: в фоне геолокация не нужна
    val location = if (isMapSupported) {
        rememberLocationState(
            // Без минимального сдвига: иначе после остановки осталась бы прежняя скорость
            request = LocationRequest { minimumDistance = 0.meters },
            headingProvider = rememberDefaultHeadingProvider(),
            headingRequest = HeadingRequest { minimumInterval = 200.milliseconds },
        )
    } else {
        null
    }
    LaunchedEffect(location) {
        snapshotFlow { location?.lastLocation?.position }.filterNotNull().collect {
            routeViewModel.onMove(GeoPoint(lat = it.latitude, lon = it.longitude))
        }
    }
    val requestUserLocation = rememberLocationRequester {
        viewModel.onUserLocation(it)
        routeViewModel.onLocation(it)
    }
    val buildRoute = { place: Place ->
        viewModel.onRouteRequested(place)
        routeViewModel.onRouteClick(place)
        requestUserLocation()
    }
    // Точку на карте показываем сразу; если отказали, повторный запрос — только по кнопке
    var locationRequested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (isMapSupported && !locationRequested) {
            locationRequested = true
            requestUserLocation()
        }
    }
    // Маршрут попросили на экране подробностей
    LaunchedEffect(routeTo) {
        if (routeTo != null) {
            buildRoute(routeTo)
            onRouteHandled()
        }
    }
    PlacesScreen(
        city = city,
        state = state,
        route = route,
        location = location,
        onBuildRoute = buildRoute,
        onTravelModeSelected = routeViewModel::onModeSelected,
        onCloseRoute = routeViewModel::onClose,
        onFollowingChanged = routeViewModel::onFollowingChanged,
        onFilterSelected = viewModel::onFilterSelected,
        onSearch = viewModel::onSearch,
        onSearchClear = viewModel::onSearchClear,
        onRecentSelected = {
            routeViewModel.onClose()
            viewModel.onRecentSelected(it)
        },
        onRecentClear = viewModel::onRecentClear,
        onPlaceSelected = viewModel::onPlaceSelected,
        onBuildingClick = viewModel::onBuildingClick,
        onFavoriteToggle = viewModel::onFavoriteToggle,
        onResultsShown = viewModel::onResultsShown,
        onAreaVisible = viewModel::onAreaVisible,
        onMyLocationClick = {
            viewModel.onMyLocationClick()
            requestUserLocation()
        },
        onFocused = viewModel::onFocused,
        onLocationFailedShown = viewModel::onLocationFailedShown,
        onRetry = viewModel::onRetry,
        onChangeCity = onChangeCity,
        onOpenDetails = onOpenDetails,
        onOpenProfile = onOpenProfile,
    )
}

/** Главный экран города: карта, а список открывается поверх неё. Только отрисовка состояния. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesScreen(
    city: City,
    state: PlacesUiState,
    route: RouteUiState?,
    /** Живое местоположение и направление; null там, где карты нет. */
    location: LocationState?,
    onBuildRoute: (Place) -> Unit,
    onTravelModeSelected: (TravelMode) -> Unit,
    onCloseRoute: () -> Unit,
    onFollowingChanged: (Boolean) -> Unit,
    onFilterSelected: (PlaceFilter) -> Unit,
    onSearch: (String) -> Unit,
    onSearchClear: () -> Unit,
    onRecentSelected: (Place) -> Unit,
    onRecentClear: () -> Unit,
    /** null — карточку закрыли. */
    onPlaceSelected: (Place?) -> Unit,
    onBuildingClick: (GeoPoint) -> Unit,
    onFavoriteToggle: (Place) -> Unit,
    onResultsShown: () -> Unit,
    onAreaVisible: (BoundingBox) -> Unit,
    onMyLocationClick: () -> Unit,
    onFocused: (GeoPoint) -> Unit,
    onLocationFailedShown: () -> Unit,
    onRetry: () -> Unit,
    onChangeCity: () -> Unit,
    onOpenDetails: (Place) -> Unit,
    onOpenProfile: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.locationFailed) {
        if (state.locationFailed) {
            snackbar.showSnackbar(
                message = "Не удалось определить местоположение. Проверьте, что геолокация включена и разрешена",
                duration = SnackbarDuration.Long,
            )
            onLocationFailedShown()
        }
    }
    var listOpen by rememberSaveable { mutableStateOf(false) }
    val controls = @Composable { modifier: Modifier ->
        TopControls(
            city, state, onChangeCity, onFilterSelected, onSearch, onSearchClear,
            // Без карты показать место можно только на экране подробностей
            onRecentSelected = { if (isMapSupported) onRecentSelected(it) else onOpenDetails(it) },
            onRecentClear = onRecentClear,
            onOpenList = { listOpen = true },
            onOpenProfile = onOpenProfile,
            modifier = modifier,
        )
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        // Без клавиатуры: карта не должна сдвигаться, когда открывают поиск
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
    ) { padding ->
        if (isMapSupported) {
            // Карта занимает весь экран, отступы нужны только тому, что лежит поверх неё
            MapWithList(
                city, state, route, location, padding, controls, onBuildRoute, onTravelModeSelected, onCloseRoute, onFollowingChanged,
                onMyLocationClick, onFocused, onPlaceSelected, onBuildingClick, onFavoriteToggle, onResultsShown, onAreaVisible, onRetry,
                onOpenDetails, listOpen, onCloseList = { listOpen = false },
            )
        } else {
            Column(Modifier.padding(padding).fillMaxSize()) {
                // Подсказки поиска ложатся поверх списка
                controls(Modifier.zIndex(1f))
                PlacesContentOverlay(state, onRetry)
                (state.content as? PlacesContent.Success)?.let { content ->
                    PlacesList(content.places) {
                        onPlaceSelected(it)
                        onOpenDetails(it)
                    }
                }
            }
        }
    }
}

/** Поиск, список и категории. Фон непрозрачный: всё это лежит прямо на карте. */
@Composable
private fun TopControls(
    city: City,
    state: PlacesUiState,
    onChangeCity: () -> Unit,
    onFilterSelected: (PlaceFilter) -> Unit,
    onSearch: (String) -> Unit,
    onSearchClear: () -> Unit,
    onRecentSelected: (Place) -> Unit,
    onRecentClear: () -> Unit,
    onOpenList: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        if (searchOpen) {
            // Высота как у закрытой строки, остальное ложится поверх: изменение отступов прерывает движение карты
            Column(Modifier.zIndex(1f).height(SearchHeight).wrapContentHeight(Alignment.Top, unbounded = true)) {
                SearchField(
                    recent = state.recent,
                    onRecentSelected = {
                        searchOpen = false
                        onRecentSelected(it)
                    },
                    onRecentClear = onRecentClear,
                    onSearch = {
                        searchOpen = false
                        onSearch(it)
                    },
                    onClose = { searchOpen = false },
                )
            }
        } else {
            SearchBar(city, state, onOpenSearch = { searchOpen = true }, onSearchClear, onChangeCity, onFilterSelected, onOpenProfile)
        }
        ChipRow {
            // Без карты список и так на экране
            if (isMapSupported) {
                ElevatedAssistChip(
                    onClick = onOpenList,
                    enabled = (state.content as? PlacesContent.Success)?.places?.isNotEmpty() == true,
                    label = { Text("Список") },
                    leadingIcon = { Icon(ListIcon, contentDescription = null, Modifier.size(18.dp)) },
                    shape = CircleShape,
                )
            }
            state.chips.forEach { filter ->
                ElevatedFilterChip(
                    selected = state.searchText == null && filter == state.selectedFilter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(filter.title) },
                    shape = CircleShape,
                    colors = chipColors(),
                )
            }
        }
    }
}

/** Поиск, город и избранное одной строкой: на карте меньше отдельных кнопок. */
@Composable
private fun SearchBar(
    city: City,
    state: PlacesUiState,
    onOpenSearch: () -> Unit,
    onSearchClear: () -> Unit,
    onChangeCity: () -> Unit,
    onFilterSelected: (PlaceFilter) -> Unit,
    onOpenProfile: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 480.dp).fillMaxWidth().height(SearchHeight),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onOpenSearch)
                    .padding(start = 16.dp),
            ) {
                Icon(SearchIcon, contentDescription = null)
                Text(
                    text = state.searchText ?: "Поиск",
                    color = if (state.searchText == null) MaterialTheme.colorScheme.onSurfaceVariant else LocalContentColor.current,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.searchText != null) {
                IconButton(onClick = onSearchClear) { Icon(CloseIcon, contentDescription = "Сбросить поиск") }
            }
            TextButton(onClick = onChangeCity, contentPadding = PaddingValues(start = 12.dp, end = 4.dp)) {
                Text(city.name, Modifier.widthIn(max = 110.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(DropDownIcon, contentDescription = "Сменить город")
            }
            val favoritesShown = state.searchText == null && state.selectedFilter == PlaceFilter.FAVORITES
            IconToggleButton(
                checked = favoritesShown,
                onCheckedChange = { onFilterSelected(PlaceFilter.FAVORITES) },
            ) {
                Icon(if (favoritesShown) StarIcon else StarBorderIcon, contentDescription = PlaceFilter.FAVORITES.title)
            }
            // Во время поиска место нужнее запросу
            if (state.searchText == null) {
                IconButton(onClick = onOpenProfile, modifier = Modifier.padding(end = 4.dp)) {
                    Icon(ProfileIcon, contentDescription = "Профиль")
                }
            }
        }
    }
}

private val SearchHeight = 56.dp

/** Карточки поверх карты. */
internal val CardShape = RoundedCornerShape(28.dp)

/** Выбранное должно быть заметно и на пёстрой карте. */
@Composable
private fun chipColors() = FilterChipDefaults.elevatedFilterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
)

/** Не LazyRow: тот занимает всю ширину и не пропускает нажатия на карту справа от чипсов. */
@Composable
private fun ChipRow(content: @Composable RowScope.() -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapWithList(
    city: City,
    state: PlacesUiState,
    route: RouteUiState?,
    location: LocationState?,
    padding: PaddingValues,
    topControls: @Composable (Modifier) -> Unit,
    onBuildRoute: (Place) -> Unit,
    onTravelModeSelected: (TravelMode) -> Unit,
    onCloseRoute: () -> Unit,
    onFollowingChanged: (Boolean) -> Unit,
    onMyLocationClick: () -> Unit,
    onFocused: (GeoPoint) -> Unit,
    onPlaceSelected: (Place?) -> Unit,
    onBuildingClick: (GeoPoint) -> Unit,
    onFavoriteToggle: (Place) -> Unit,
    onResultsShown: () -> Unit,
    onAreaVisible: (BoundingBox) -> Unit,
    onRetry: () -> Unit,
    onOpenDetails: (Place) -> Unit,
    listOpen: Boolean,
    onCloseList: () -> Unit,
) {
    val content = state.content as? PlacesContent.Success
    val places = content?.places.orEmpty()
    // Другая категория или запрос — сообщение снова нужно
    var emptyMessageHidden by rememberSaveable(state.selectedFilter, state.searchText, state.content) {
        mutableStateOf(false)
    }
    val selected = state.selected
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val sides = PaddingValues(
        start = padding.calculateStartPadding(direction),
        end = padding.calculateEndPadding(direction),
    )
    var controlsHeight by remember { mutableStateOf(0.dp) }
    val following = route?.following == true

    // В пути экран не гаснет: иначе карта остановится
    Box(Modifier.fillMaxSize().then(if (following) Modifier.keepScreenOn() else Modifier)) {
        PlacesMap(
            city = city,
            places = places,
            selected = route?.place ?: selected,
            userLocation = state.userLocation,
            location = location,
            following = following,
            onFollowStopped = { onFollowingChanged(false) },
            focusTarget = state.focusTarget,
            onFocused = onFocused,
            showResults = state.showResults,
            onResultsShown = onResultsShown,
            onAreaVisible = onAreaVisible,
            covered = PaddingValues(
                start = padding.calculateStartPadding(direction),
                top = controlsHeight,
                end = padding.calculateEndPadding(direction),
                bottom = padding.calculateBottomPadding(),
            ),
            routeContent = route?.content as? RouteContent.Success,
            onPlaceClick = { id ->
                onPlaceSelected(places.find { it.id == id })
                onCloseRoute()
            },
            onMapClick = { if (content?.places?.isEmpty() == true) emptyMessageHidden = true },
            // Здания занимают почти всю карту: случайное нажатие не должно сбрасывать маршрут
            onBuildingClick = { if (route == null) onBuildingClick(it) },
        )
        if (!emptyMessageHidden) PlacesContentOverlay(state, onRetry)
        // Чтобы часы и значки системы не сливались с картой
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(padding.calculateTopPadding())
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
        )
        topControls(
            Modifier
                .onSizeChanged { controlsHeight = with(density) { it.height.toDp() } }
                .padding(sides)
                .padding(top = padding.calculateTopPadding() + 8.dp),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            // Снизу — отступ под подпись OpenStreetMap: по лицензии она должна быть видна
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(sides)
                .padding(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding() + 80.dp),
        ) {
            MyLocationButton(state.locating, onMyLocationClick, Modifier.align(Alignment.End))
            if (route != null) {
                RoutePanel(
                    state = route,
                    onStart = { onFollowingChanged(true) },
                    onModeSelected = onTravelModeSelected,
                    onRetry = { onBuildRoute(route.place) },
                    onClose = onCloseRoute,
                )
            } else {
                if (state.findingAddress) FindingAddressCard(onClose = { onPlaceSelected(null) })
                selected?.let {
                    PlaceCard(
                        place = it,
                        favorite = state.favorites.any { saved -> saved.id == it.id },
                        onFavoriteToggle = { onFavoriteToggle(it) },
                        onBuildRoute = { onBuildRoute(it) },
                        onOpenDetails = { onOpenDetails(it) },
                        onClose = { onPlaceSelected(null) },
                    )
                }
            }
        }
    }

    if (listOpen) {
        ModalBottomSheet(onDismissRequest = onCloseList) {
            Text(
                text = "Найдено: ${places.size}" + if (content?.truncated == true) "+" else "",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
            PlacesList(
                places = places,
                onPlaceClick = { place ->
                    onPlaceSelected(place)
                    onCloseList()
                },
            )
        }
    }
}

@Composable
private fun MyLocationButton(locating: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SmallFloatingActionButton(onClick = { if (!locating) onClick() }, modifier = modifier) {
        if (locating) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        } else {
            Icon(MyLocationIcon, contentDescription = "Моё местоположение")
        }
    }
}

/** Загрузка, ошибка и пустой результат. */
@Composable
private fun PlacesContentOverlay(state: PlacesUiState, onRetry: () -> Unit) {
    when (val content = state.content) {
        PlacesContent.Loading -> CenteredBox { CircularProgressIndicator() }
        is PlacesContent.Error -> CenteredBox { Card(shape = CardShape) { ErrorState(content.message, onRetry) } }
        is PlacesContent.Success -> if (content.places.isEmpty()) {
            CenteredBox {
                Card(shape = CardShape) {
                    Text(
                        text = when {
                            state.searchText != null -> "По запросу «${state.searchText}» ничего не нашлось"
                            state.selectedFilter == PlaceFilter.FAVORITES && state.favorites.isEmpty() ->
                                "Нажмите на звёздочку у места, и оно появится здесь"
                            else -> "Здесь пока ничего нет"
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FindingAddressCard(onClose: () -> Unit) {
    ElevatedCard(Modifier.widthIn(max = 480.dp).fillMaxWidth(), shape = CardShape) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(start = 16.dp),
        ) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Text("Определяем адрес…", Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(CloseIcon, contentDescription = "Закрыть") }
        }
    }
}

@Composable
private fun PlaceCard(
    place: Place,
    favorite: Boolean,
    onFavoriteToggle: () -> Unit,
    onBuildRoute: () -> Unit,
    onOpenDetails: () -> Unit,
    onClose: () -> Unit,
) {
    ElevatedCard(onClick = onOpenDetails, shape = CardShape, modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
        Row {
            Column(Modifier.weight(1f).padding(start = 20.dp, top = 16.dp)) {
                Text(place.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = place.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            WatchButton(place)
            FavoriteButton(favorite, onFavoriteToggle)
            IconButton(onClick = onClose) { Icon(CloseIcon, contentDescription = "Закрыть") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
            Button(onClick = onBuildRoute, modifier = Modifier.weight(1f)) {
                Icon(DirectionsIcon, contentDescription = null, Modifier.padding(end = 8.dp).size(18.dp))
                Text("Маршрут", maxLines = 1)
            }
            FilledTonalButton(onClick = onOpenDetails, modifier = Modifier.weight(1f)) { Text("Подробнее", maxLines = 1) }
        }
    }
}

@Composable
internal fun FavoriteButton(favorite: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = if (favorite) StarIcon else StarBorderIcon,
            contentDescription = if (favorite) "Убрать из избранного" else "Добавить в избранное",
            tint = if (favorite) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        )
    }
}

/** Поле поиска: занимает много места, поэтому видно, только пока в него вводят. */
@Composable
private fun SearchField(
    recent: List<Place>,
    onRecentSelected: (Place) -> Unit,
    onRecentClear: () -> Unit,
    onSearch: (String) -> Unit,
    onClose: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val submit = { if (text.isNotBlank()) onSearch(text) }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = onClose)

    val background = MaterialTheme.colorScheme.surface
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text("Адрес, название, больница…") },
        singleLine = true,
        leadingIcon = {
            IconButton(onClick = onClose) { Icon(CloseIcon, contentDescription = "Закрыть поиск") }
        },
        trailingIcon = {
            IconButton(onClick = submit, enabled = text.isNotBlank()) { Icon(SearchIcon, contentDescription = "Найти") }
        },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { submit() }),
        shape = CardShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = background,
            unfocusedContainerColor = background,
        ),
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .focusRequester(focus),
    )
    val query = text.trim()
    val suggestions = recent.filter {
        it.name.contains(query, ignoreCase = true) || it.address.orEmpty().contains(query, ignoreCase = true)
    }
    if (suggestions.isNotEmpty()) RecentPlaces(suggestions, onRecentSelected, onRecentClear)
}

/** Недавние места этого города. */
@Composable
private fun RecentPlaces(places: List<Place>, onSelected: (Place) -> Unit, onClear: () -> Unit) {
    ElevatedCard(
        Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .heightIn(max = 280.dp),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp)) {
                Text("Недавние", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onClear) { Text("Очистить") }
            }
            places.forEach { place ->
                Column(
                    Modifier
                        .clickable(role = Role.Button) { onSelected(place) }
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(place.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = place.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlacesList(places: List<Place>, onPlaceClick: (Place) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(places, key = { it.id }) { place ->
            ListItem(
                // Фон шторки: иначе строки другого оттенка, чем её шапка
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { onPlaceClick(place) },
                supportingContent = { Text(place.summary) },
            ) {
                Text(place.name)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(24.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = onRetry) { Text("Повторить") }
    }
}

@Composable
private fun CenteredBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        content()
    }
}

// Material-иконки: ради нескольких штук не тянем библиотеку
private val DropDownIcon by lazy { icon("ArrowDropDown", "M7,10l5,5 5,-5z") }
private val SearchIcon by lazy {
    icon(
        "Search",
        "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16" +
            "c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5z" +
            "M9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z",
    )
}
internal val CloseIcon by lazy {
    icon(
        "Close",
        "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z",
    )
}
private val ProfileIcon by lazy {
    icon(
        "Person",
        "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4z" +
            "M12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z",
    )
}
private val StarIcon by lazy {
    icon("Star", "M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21z")
}
private val StarBorderIcon by lazy {
    icon(
        "StarBorder",
        "M22,9.24l-7.19,-0.62L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21 12,17.27 18.18,21l-1.63,-7.03L22,9.24z" +
            "M12,15.4l-3.76,2.27 1,-4.28 -3.32,-2.88 4.38,-0.38L12,6.1l1.71,4.04 4.38,0.38 -3.32,2.88 1,4.28L12,15.4z",
    )
}
private val ListIcon by lazy {
    icon("List", "M3,13h2v-2H3v2zM3,17h2v-2H3v2zM3,9h2V7H3v2zM7,13h14v-2H7v2zM7,17h14v-2H7v2zM7,7v2h14V7H7z")
}
private val DirectionsIcon by lazy {
    icon(
        "Directions",
        "M21.71,11.29l-9,-9c-0.39,-0.39 -1.02,-0.39 -1.41,0l-9,9c-0.39,0.39 -0.39,1.02 0,1.41l9,9c0.39,0.39 1.02,0.39 1.41,0" +
            "l9,-9c0.39,-0.38 0.39,-1.01 0,-1.41zM14,14.5V12h-4v3H8v-4c0,-0.55 0.45,-1 1,-1h5V7.5l3.5,3.5 -3.5,3.5z",
    )
}
internal val WatchIcon by lazy {
    icon(
        "Watch",
        "M20,12c0,-2.54 -1.19,-4.81 -3.04,-6.27L16,0H8l-0.95,5.73C5.19,7.19 4,9.45 4,12s1.19,4.81 3.05,6.27L8,24h8" +
            "l0.96,-5.73C18.81,16.81 20,14.54 20,12zM6,12c0,-3.31 2.69,-6 6,-6s6,2.69 6,6 -2.69,6 -6,6 -6,-2.69 -6,-6z",
    )
}
private val MyLocationIcon by lazy {
    icon(
        "MyLocation",
        "M12,8c-2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4 -1.79,-4 -4,-4z" +
            "M20.94,11c-0.46,-4.17 -3.77,-7.48 -7.94,-7.94V1h-2v2.06C6.83,3.52 3.52,6.83 3.06,11H1v2h2.06" +
            "c0.46,4.17 3.77,7.48 7.94,7.94V23h2v-2.06c4.17,-0.46 7.48,-3.77 7.94,-7.94H23v-2h-2.06z" +
            "M12,19c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z",
    )
}

internal fun icon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black))
        .build()
