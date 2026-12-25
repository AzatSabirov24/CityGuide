package com.ascoding.cityguide.core.network

internal actual val serverHost: String = "localhost"

// Это свойство есть только в упакованном приложении (dmg, msi, deb), при запуске через Gradle его нет
internal actual val isDebugBuild: Boolean = System.getProperty("jpackage.app-path") == null
