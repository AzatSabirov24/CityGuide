plugins {
    alias(libs.plugins.cityguide.feature)
}

kotlin {
    // Тема карточки Google
    android { androidResources { enable = true } }
    sourceSets {
        // Карта MapLibre
        commonMain.dependencies {
            implementation(libs.maplibre.compose)
            // Фото мест
            implementation(libs.coil.compose)
            implementation(libs.coil.networkKtor)
            // Избранное и недавние места
            implementation(libs.multiplatform.settings)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutinesTest)
            implementation(libs.multiplatform.settings.test)
        }
        androidMain.dependencies {
            // Запрос разрешения на геолокацию
            implementation(libs.androidx.activity.compose)
            // Карточка Google с рейтингом и фото
            implementation(libs.google.places)
            implementation(libs.androidx.fragment)
            // На Android движок карты подключается отдельно; OpenGL ES есть и на старых телефонах
            runtimeOnly(libs.maplibre.nativeRuntimeOpengl)
        }
    }
}
