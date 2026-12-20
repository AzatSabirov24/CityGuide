plugins {
    alias(libs.plugins.cityguide.kmpLibrary)
    alias(libs.plugins.kotlinSerialization)
}

// Общие с сервером модели и API-контракт
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serializationJson)
        }
    }
}
