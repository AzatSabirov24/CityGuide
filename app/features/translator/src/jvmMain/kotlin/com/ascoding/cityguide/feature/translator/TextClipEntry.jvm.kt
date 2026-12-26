package com.ascoding.cityguide.feature.translator

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import java.awt.datatransfer.StringSelection

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun textClipEntry(text: String) = ClipEntry(StringSelection(text))
