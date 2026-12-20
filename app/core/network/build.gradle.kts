plugins {
    alias(libs.plugins.cityguide.kmpLibrary)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            api(libs.ktor.clientCore)
            implementation(libs.ktor.clientContentNegotiation)
            implementation(libs.ktor.serializationKotlinxJson)
        }
        // Движок HTTP-клиента под каждую платформу; Ktor выбирает его автоматически
        androidMain.dependencies { implementation(libs.ktor.clientOkhttp) }
        jvmMain.dependencies { implementation(libs.ktor.clientOkhttp) }
        iosMain.dependencies { implementation(libs.ktor.clientDarwin) }
        webMain.dependencies { implementation(libs.ktor.clientJs) }
    }
}
