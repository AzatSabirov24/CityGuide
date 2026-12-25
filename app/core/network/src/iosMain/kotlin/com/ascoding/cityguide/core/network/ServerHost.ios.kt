package com.ascoding.cityguide.core.network

import kotlin.experimental.ExperimentalNativeApi

// Симулятор iOS делит сеть с Mac, поэтому localhost работает напрямую.
internal actual val serverHost: String = "localhost"

@OptIn(ExperimentalNativeApi::class)
internal actual val isDebugBuild: Boolean = Platform.isDebugBinary
