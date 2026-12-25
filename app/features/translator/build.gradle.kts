plugins {
    alias(libs.plugins.cityguide.feature)
}

kotlin {
    sourceSets {
        // Системный диалог распознавания речи
        androidMain.dependencies { implementation(libs.androidx.activity.compose) }
        commonTest.dependencies { implementation(libs.kotlinx.coroutinesTest) }
    }
}
