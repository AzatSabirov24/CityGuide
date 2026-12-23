package com.ascoding.cityguide.wear

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.ascoding.cityguide.feature.places.formatDistance
import com.ascoding.cityguide.feature.places.summary
import com.ascoding.cityguide.model.Place

@Composable
fun SearchScreen(state: SearchState, onSearch: (String) -> Unit, onNavigate: (Place) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val field = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val search = {
        // Клавиатура закрывает весь экран: убираем её, иначе результатов не видно
        focusManager.clearFocus()
        onSearch(text)
    }
    val voice = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
            text = it
            onSearch(it)
        }
    }
    val speak: () -> Unit = {
        try {
            voice.launch(voiceIntent())
        } catch (_: ActivityNotFoundException) {
            // На часах нет распознавания речи; микрофон может быть на самой клавиатуре
            field.requestFocus()
        }
    }

    val list = rememberScalingLazyListState(initialCenterItemIndex = 0)
    // Новый поиск — показываем список с начала
    LaunchedEffect(state) { list.scrollToItem(0) }
    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(state = list, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            if (state == SearchState.Idle) item { ListHeader { Text("Куда идём?") } }
            item(key = "query") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QueryField(text, { text = it }, search, Modifier.weight(1f).focusRequester(field))
                    FilledIconButton(onClick = speak) { Icon(MicIcon, contentDescription = "Сказать") }
                }
            }
            when (state) {
                SearchState.Idle -> item { Hint("Напишите или скажите адрес или название места") }
                is SearchState.Loading -> item { CircularProgressIndicator(Modifier.padding(top = 8.dp)) }
                is SearchState.Error -> {
                    item { Hint("Не удалось найти: нет связи с сервером") }
                    item { Button(onClick = { onSearch(state.query) }) { Text("Повторить") } }
                }
                is SearchState.Found -> {
                    if (state.places.isEmpty()) item { Hint("Ничего не нашлось. Попробуйте другое название") }
                    items(state.places, key = { it.place.id }) { found -> FoundPlaceButton(found) { onNavigate(found.place) } }
                }
            }
        }
    }
}

@Composable
private fun QueryField(text: String, onChange: (String) -> Unit, onSearch: () -> Unit, modifier: Modifier) = BasicTextField(
    value = text,
    onValueChange = onChange,
    singleLine = true,
    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
    decorationBox = { input ->
        Box(
            Modifier
                .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            if (text.isEmpty()) {
                Text("Поиск", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            input()
        }
    },
    modifier = modifier,
)

@Composable
private fun Hint(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    textAlign = TextAlign.Center,
    modifier = Modifier.padding(horizontal = 16.dp),
)

/** Нажимается вся строка: по одной галочке на часах трудно попасть. */
@Composable
private fun FoundPlaceButton(found: FoundPlace, onClick: () -> Unit) = Button(
    onClick = onClick,
    colors = ButtonDefaults.filledTonalButtonColors(),
    icon = { Icon(CheckIcon, contentDescription = "Построить маршрут", tint = MaterialTheme.colorScheme.primary) },
    label = { Text(found.place.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
    secondaryLabel = {
        Text(
            text = listOfNotNull(found.distanceMeters?.let(::formatDistance), found.place.summary).joinToString(" · "),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    },
    modifier = Modifier.fillMaxWidth(),
)

private fun voiceIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
    // Адреса в базе на русском, а язык часов может быть другим
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Адрес или название")
