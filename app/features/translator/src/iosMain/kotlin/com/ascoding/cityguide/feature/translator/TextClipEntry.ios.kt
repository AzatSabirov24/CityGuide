package com.ascoding.cityguide.feature.translator

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun textClipEntry(text: String) = ClipEntry.withPlainText(text)
