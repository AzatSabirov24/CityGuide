package com.ascoding.cityguide.feature.translator

import androidx.compose.ui.platform.ClipEntry

/** Простой текст для буфера обмена: общего конструктора у Compose нет. */
internal expect fun textClipEntry(text: String): ClipEntry
