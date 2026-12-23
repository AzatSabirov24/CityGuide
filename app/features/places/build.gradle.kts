plugins {
    alias(libs.plugins.cityguide.feature)
}

kotlin {
    sourceSets {
        // Карта MapLibre
        commonMain.dependencies {
            implementation(libs.maplibre.compose)
            // Фото мест
            implementation(libs.coil.compose)
            implementation(libs.coil.networkKtor)
        }
        commonTest.dependencies { implementation(libs.kotlinx.coroutinesTest) }
        androidMain.dependencies {
            // Запрос разрешения на геолокацию
            implementation(libs.androidx.activity.compose)
            // На Android движок карты подключается отдельно; OpenGL ES есть и на старых телефонах
            runtimeOnly(libs.maplibre.nativeRuntimeOpengl)
        }
    }
}
