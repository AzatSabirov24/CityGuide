plugins {
    alias(libs.plugins.cityguide.feature)
}

kotlin {
    sourceSets {
        // Запрос разрешения на геолокацию
        androidMain.dependencies { implementation(libs.androidx.activity.compose) }
    }
}
