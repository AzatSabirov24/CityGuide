package com.ascoding.cityguide.core.network

import android.os.Build

// Эмулятор обращается к хост-машине по 10.0.2.2. На реальном телефоне этого адреса нет:
// подключите его по USB и пробросьте порт командой `adb reverse tcp:8080 tcp:8080`.
internal actual val serverHost: String =
    if (Build.HARDWARE in setOf("ranchu", "goldfish")) "10.0.2.2" else "localhost"
