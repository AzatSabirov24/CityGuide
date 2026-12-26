package com.ascoding.cityguide

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.ascoding.cityguide.feature.cities.CityPickerSheet
import com.ascoding.cityguide.feature.places.LocalWatchLink
import com.ascoding.cityguide.feature.places.WatchLink
import com.ascoding.cityguide.feature.places.navigation.ChipsKey
import com.ascoding.cityguide.feature.places.navigation.PlacesKey
import com.ascoding.cityguide.feature.places.navigation.ProfileKey
import com.ascoding.cityguide.feature.places.navigation.placeDetailsEntry
import com.ascoding.cityguide.feature.places.navigation.placesEntry
import com.ascoding.cityguide.feature.places.navigation.placesNavKeys
import com.ascoding.cityguide.feature.places.navigation.profileEntries
import com.ascoding.cityguide.feature.translator.TranslatorViewModel
import com.ascoding.cityguide.feature.translator.navigation.TranslatorKey
import com.ascoding.cityguide.feature.translator.navigation.translatorEntry
import com.ascoding.cityguide.feature.translator.navigation.translatorNavKeys
import com.ascoding.cityguide.model.Place
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/**
 * Все ключи навигации. Back stack сохраняется через kotlinx.serialization,
 * а на iOS и Web нет рефлексии — поэтому подклассы NavKey регистрируются явно.
 */
private val navigationConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            placesNavKeys()
            translatorNavKeys()
        }
    }
}

/**
 * Экран поверх карты. Обычный переход убирает карту из композиции, и при возврате
 * она загружается заново — закрытие экрана от этого тормозит.
 */
private data class OverMapScene(
    val entry: NavEntry<NavKey>,
    override val previousEntries: List<NavEntry<NavKey>>,
) : OverlayScene<NavKey> {
    override val key: Any = entry.contentKey
    override val entries = listOf(entry)
    // Под экраном только карта: два экрана поверх неё NavDisplay рисует в обратном порядке, и новый не видно
    override val overlaidEntries = previousEntries.take(1)
    override val content = @Composable { entry.Content() }
}

/** Карта — корень, всё остальное открывается поверх неё. */
private class OverMapStrategy : SceneStrategy<NavKey> {
    override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): Scene<NavKey>? =
        if (entries.size > 1) OverMapScene(entries.last(), entries.dropLast(1)) else null
}

/** [watchLink] — часы, на которые можно отправить маршрут; есть только на Android. */
@Composable
fun App(watchLink: WatchLink? = null) = CompositionLocalProvider(LocalWatchLink provides watchLink) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        // Back stack — обычный список ключей, которым владеем мы сами
        val startCity = remember { LastCity.load() }
        val backStack = rememberNavBackStack(navigationConfig, PlacesKey(startCity))
        var cityPickerOpen by rememberSaveable { mutableStateOf(false) }
        // Передаёт место с экрана подробностей на карту
        var routeTo by remember { mutableStateOf<Place?>(null) }

        // Живёт дольше экрана: текст не пропадает, пока смотрят на карту
        val translator = viewModel { TranslatorViewModel(AppContainer.translatorRepository) }

        // Корень не убираем: при двойном нажатии «Закрыть» стек остался бы пустым
        val goBack: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

        // Переводчик лежит поверх остальных экранов: «Карта» возвращает туда, откуда его открыли
        val translatorOpen = backStack.last() == TranslatorKey
        Scaffold(
            // Отступы сверху и по бокам экраны делают сами, здесь только высота меню
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = !translatorOpen,
                        onClick = { if (translatorOpen) goBack() },
                        icon = { Icon(MapIcon, contentDescription = null) },
                        label = { Text("Карта") },
                    )
                    NavigationBarItem(
                        selected = translatorOpen,
                        onClick = { if (!translatorOpen) backStack.add(TranslatorKey) },
                        icon = { Icon(TranslateIcon, contentDescription = null) },
                        label = { Text("Переводчик") },
                    )
                }
            },
        ) { padding ->
            // Отступ именно снаружи: экраны поверх карты NavDisplay рисует мимо своего modifier, и меню закрыло бы их низ
            Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                NavDisplay(
                    backStack = backStack,
                    onBack = goBack,
                    sceneStrategies = remember { listOf(OverMapStrategy()) },
                    entryDecorators = listOf(
                        // Сохранение rememberSaveable-состояния каждого экрана
                        rememberSaveableStateHolderNavEntryDecorator(),
                        // Свой ViewModelStore на каждую запись: ViewModel очищается при уходе с экрана
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    entryProvider = entryProvider {
                        placesEntry(
                            repository = AppContainer.placesRepository,
                            routesRepository = AppContainer.routesRepository,
                            favorites = AppContainer.favorites,
                            recent = AppContainer.recentPlaces,
                            chipSettings = AppContainer.chipSettings,
                            onChangeCity = { cityPickerOpen = true },
                            onOpenDetails = { backStack.add(it) },
                            onOpenProfile = { backStack.add(ProfileKey) },
                            routeTo = { routeTo },
                            onRouteHandled = { routeTo = null },
                        )
                        placeDetailsEntry(
                            repository = AppContainer.placesRepository,
                            favorites = AppContainer.favorites,
                            onBuildRoute = { place ->
                                routeTo = place
                                goBack()
                            },
                            onBack = goBack,
                        )
                        profileEntries(AppContainer.chipSettings, onOpenChips = { backStack.add(ChipsKey) }, onBack = goBack)
                        translatorEntry(translator, onBack = goBack)
                    },
                )
            }
        }

        if (cityPickerOpen) {
            CityPickerSheet(
                repository = AppContainer.citiesRepository,
                currentCityId = (backStack.first() as? PlacesKey)?.city?.id,
                onCitySelected = { city ->
                    cityPickerOpen = false
                    LastCity.save(city)
                    // Карта — корень приложения: город меняем на месте, «Назад» к прежнему не ведёт
                    backStack[0] = PlacesKey(city)
                },
                onDismiss = { cityPickerOpen = false },
            )
        }
    }
}

// Material-иконки: ради двух штук не тянем библиотеку
private val MapIcon by lazy {
    icon(
        "Map",
        "M20.5,3l-0.16,0.03L15,5.1 9,3 3.36,4.9c-0.21,0.07 -0.36,0.25 -0.36,0.48V20.5c0,0.28 0.22,0.5 0.5,0.5l0.16,-0.03" +
            "L9,18.9l6,2.1 5.64,-1.9c0.21,-0.07 0.36,-0.25 0.36,-0.48V3.5c0,-0.28 -0.22,-0.5 -0.5,-0.5z" +
            "M15,19l-6,-2.11V5l6,2.11V19z",
    )
}
private val TranslateIcon by lazy {
    icon(
        "Translate",
        "M12.87,15.07l-2.54,-2.51 0.03,-0.03c1.74,-1.94 2.98,-4.17 3.71,-6.53H17V4h-7V2H8v2H1v1.99h11.17" +
            "C11.5,7.92 10.44,9.75 9,11.35 8.07,10.32 7.3,9.19 6.69,8h-2c0.73,1.63 1.73,3.17 2.98,4.56l-5.09,5.02L4,19l5,-5 3.11,3.11 0.76,-2.04z" +
            "M18.5,10h-2L12,22h2l1.12,-3h4.75L21,22h2l-4.5,-12z" +
            "M15.88,17l1.62,-4.33L19.12,17h-3.24z",
    )
}

private fun icon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black))
        .build()
