package com.ascoding.cityguide.feature.translator

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.ascoding.cityguide.api.ApiContract
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun TranslatorRoute(viewModel: TranslatorViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    // Карта остаётся под этим экраном: открытый на ней поиск не должен держать клавиатуру и перехватывать «Назад»
    LaunchedEffect(Unit) { focusManager.clearFocus() }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = onBack)
    val voiceInput = rememberVoiceInput(viewModel::onVoiceResult, viewModel::onVoiceDenied)
    TranslatorScreen(
        state = state,
        listening = voiceInput?.listening == true,
        onVoiceInput = voiceInput?.takeIf { it.listening || it.supports(state.from) }?.let { voice ->
            {
                // Иначе клавиатура закрыла бы кнопку остановки и перевод
                focusManager.clearFocus()
                voice.toggle(state.from)
            }
        },
        onTextChange = viewModel::onTextChange,
        onFromSelected = viewModel::onFromSelected,
        onToSelected = viewModel::onToSelected,
        onSwap = viewModel::onSwap,
        onTranslate = {
            // Иначе клавиатура закрыла бы перевод
            focusManager.clearFocus()
            viewModel.onTranslate()
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TranslatorScreen(
    state: TranslatorUiState,
    listening: Boolean,
    /** null там, где распознавания речи нет. */
    onVoiceInput: (() -> Unit)?,
    onTextChange: (String) -> Unit,
    onFromSelected: (Language) -> Unit,
    onToSelected: (Language) -> Unit,
    onSwap: () -> Unit,
    onTranslate: () -> Unit,
) {
    Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("Переводчик", fontWeight = FontWeight.SemiBold) }) }) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(padding)
                .imePadding()
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // На широком экране — колонка посередине
                .wrapContentWidth()
                .widthIn(max = 640.dp)
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        ) {
            LanguageBar(state.from, state.to, onFromSelected, onToSelected, onSwap)
            InputCard(state, listening, onVoiceInput, onTextChange, onTranslate)
            when (val result = state.result) {
                null, TranslationResult.Loading -> Unit
                // Пока слушаем, прошлая ошибка уже не важна
                is TranslationResult.Error -> if (!listening) ErrorCard(result.message)
                is TranslationResult.Success -> TranslationCard(state.to, result.text)
            }
        }
    }
}

@Composable
private fun LanguageBar(
    from: Language,
    to: Language,
    onFromSelected: (Language) -> Unit,
    onToSelected: (Language) -> Unit,
    onSwap: () -> Unit,
) {
    // Каждый обмен, и ручной, и автоматический, доворачивает стрелки на пол-оборота
    var turns by remember { mutableIntStateOf(0) }
    var previous by remember { mutableStateOf(from to to) }
    LaunchedEffect(from, to) {
        if (previous == (to to from)) turns++
        previous = from to to
    }
    val rotation by animateFloatAsState(turns * 180f)
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
            LanguagePicker("Перевести с языка", from, onFromSelected, Modifier.weight(1f))
            FilledIconButton(onClick = onSwap) {
                Icon(SwapIcon, contentDescription = "Поменять языки местами", Modifier.rotate(rotation))
            }
            LanguagePicker("Перевести на язык", to, onToSelected, Modifier.weight(1f))
        }
    }
}

@Composable
private fun InputCard(
    state: TranslatorUiState,
    listening: Boolean,
    onVoiceInput: (() -> Unit)?,
    onTextChange: (String) -> Unit,
    onTranslate: () -> Unit,
) {
    val loading = state.result == TranslationResult.Loading
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            Row {
                TextField(
                    value = state.text,
                    onValueChange = onTextChange,
                    placeholder = { Text("Введите текст", style = MaterialTheme.typography.headlineSmall) },
                    textStyle = MaterialTheme.typography.headlineSmall,
                    minLines = 4,
                    maxLines = 10,
                    // Рамка не нужна: поле — это вся карточка
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f).padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
                )
                // Место под крестик занято всегда, чтобы текст не прыгал
                Box(Modifier.padding(top = 8.dp, end = 8.dp).size(48.dp)) {
                    if (state.text.isNotEmpty()) {
                        IconButton(onClick = { onTextChange("") }) {
                            Icon(CloseIcon, contentDescription = "Очистить")
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp),
            ) {
                onVoiceInput?.let { start ->
                    if (listening) {
                        FilledIconButton(onClick = start, modifier = Modifier.size(48.dp)) {
                            Icon(StopIcon, contentDescription = "Закончить запись")
                        }
                    } else {
                        FilledTonalIconButton(onClick = start, modifier = Modifier.size(48.dp)) {
                            Icon(MicIcon, contentDescription = "Голосовой ввод")
                        }
                    }
                }
                Text(
                    text = when {
                        listening -> "Слушаю…"
                        state.text.isEmpty() -> ""
                        else -> "${state.text.length}/${ApiContract.MAX_TRANSLATE_LENGTH}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onTranslate,
                    enabled = state.text.isNotBlank() && !loading && !listening,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.padding(end = 8.dp).size(18.dp), strokeWidth = 2.dp)
                    }
                    Text("Перевести с Google")
                }
            }
        }
    }
}

@Composable
private fun TranslationCard(language: Language, text: String) {
    val uriHandler = LocalUriHandler.current
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = language.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                CopyButton(text, Modifier.offset(x = 12.dp))
            }
            SelectionContainer {
                Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 4.dp))
            }
            // Подпись рядом с переводом обязательна по правилам Google
            TextButton(
                onClick = { runCatching { uriHandler.openUri("https://translate.google.com") } },
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.align(Alignment.End),
            ) { Text("powered by Google Translate", style = MaterialTheme.typography.labelSmall) }
        }
    }
}

@Composable
private fun CopyButton(text: String, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(text) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }
    IconButton(
        onClick = {
            scope.launch {
                clipboard.setClipEntry(textClipEntry(text))
                copied = true
            }
        },
        modifier = modifier,
    ) {
        Icon(
            imageVector = if (copied) CheckIcon else CopyIcon,
            contentDescription = if (copied) "Скопировано" else "Скопировать перевод",
        )
    }
}

@Composable
private fun ErrorCard(message: String) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(message, Modifier.padding(20.dp)) }
}

@Composable
private fun LanguagePicker(
    label: String,
    selected: Language,
    onSelected: (Language) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton(
            onClick = { expanded = true },
            // С обычными отступами длинные названия не помещаются на телефоне
            contentPadding = PaddingValues(horizontal = 8.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(
                text = selected.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(DropDownIcon, contentDescription = label)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Language.entries.forEach { language ->
                DropdownMenuItem(
                    text = { Text(language.title) },
                    onClick = {
                        expanded = false
                        onSelected(language)
                    },
                )
            }
        }
    }
}

private val CardShape = RoundedCornerShape(28.dp)

// Material-иконки: ради нескольких штук не тянем библиотеку
private val DropDownIcon by lazy { icon("ArrowDropDown", "M7,10l5,5 5,-5z") }
private val SwapIcon by lazy {
    icon("SwapHoriz", "M6.99,11L3,15l3.99,4v-3H14v-2H6.99v-3zM21,9l-3.99,-4v3H10v2h7.01v3L21,9z")
}

private val CloseIcon by lazy {
    icon("Close", "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z")
}
private val StopIcon by lazy { icon("Stop", "M6,6h12v12H6z") }
private val CheckIcon by lazy { icon("Check", "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z") }
private val CopyIcon by lazy {
    icon(
        "ContentCopy",
        "M16,1L4,1c-1.1,0 -2,0.9 -2,2v14h2L4,3h12L16,1zM19,5L8,5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h11" +
            "c1.1,0 2,-0.9 2,-2L21,7c0,-1.1 -0.9,-2 -2,-2zM19,21L8,21L8,7h11v14z",
    )
}

private val MicIcon by lazy {
    icon(
        "Mic",
        "M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3z" +
            "M17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z",
    )
}

private fun icon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), fill = SolidColor(Color.Black))
        .build()
