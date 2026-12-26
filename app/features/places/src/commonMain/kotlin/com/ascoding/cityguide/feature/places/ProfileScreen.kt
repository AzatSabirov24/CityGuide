package com.ascoding.cityguide.feature.places

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.ascoding.cityguide.feature.places.data.ChipSettings

/** Профиль: пока здесь только настройки карты. */
@Composable
internal fun ProfileScreen(chips: List<PlaceFilter>, onOpenChips: () -> Unit, onBack: () -> Unit) {
    OverMapScreen("Профиль", closeLabel = "Закрыть", onBack) {
        ListItem(
            supportingContent = {
                Text(chips.joinToString { it.title }, maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            trailingContent = { Icon(ChevronIcon, contentDescription = null) },
            modifier = Modifier.clickable(role = Role.Button, onClick = onOpenChips),
        ) { Text("Категории на карте") }
    }
}

/** Выбор чипсов. Сохраняется сразу, поэтому отдельной кнопки сохранения нет. */
@Composable
internal fun ChipsScreen(
    chips: List<PlaceFilter>,
    onToggle: (PlaceFilter) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    OverMapScreen("Категории на карте", closeLabel = "Готово", onBack) {
        Text(
            text = "Отметьте, что показывать кнопками на карте. Нужна хотя бы одна категория",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        FilterGroup.entries.forEach { group ->
            Text(
                text = group.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                PlaceFilter.entries.filter { it.group == group }.forEach { filter ->
                    // Без галочки: от неё соседние чипсы прыгали бы
                    FilterChip(
                        selected = filter in chips,
                        onClick = { onToggle(filter) },
                        label = { Text(filter.title) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
        }
        TextButton(
            onClick = onReset,
            enabled = chips != ChipSettings.DEFAULT,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
        ) { Text("Вернуть как было") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverMapScreen(
    title: String,
    closeLabel: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val focusManager = LocalFocusManager.current
    // Карта остаётся под этим экраном: открытый на ней поиск не должен держать клавиатуру и перехватывать «Назад»
    LaunchedEffect(Unit) { focusManager.clearFocus() }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = onBack)
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(title) }, actions = { TextButton(onClick = onBack) { Text(closeLabel) } })
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .wrapContentWidth()
                .widthIn(max = 640.dp),
            content = content,
        )
    }
}

private val ChevronIcon by lazy { icon("ChevronRight", "M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z") }
