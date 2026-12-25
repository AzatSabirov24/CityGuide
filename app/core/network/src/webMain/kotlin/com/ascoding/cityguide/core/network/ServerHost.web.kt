package com.ascoding.cityguide.core.network

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

// Общий actual для js и wasmJs: оба таргета входят в source set webMain.
internal actual val serverHost: String = "localhost"

@OptIn(ExperimentalWasmJsInterop::class)
private fun pageHost(): String = js("window.location.hostname")

// Сайт открыт с этого компьютера — значит, идёт разработка
internal actual val isDebugBuild: Boolean = pageHost() in setOf("localhost", "127.0.0.1")
