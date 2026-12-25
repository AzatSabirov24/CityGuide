import java.util.Properties
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    js {
        browser()
        binaries.executable()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":app:shared"))

            implementation(libs.compose.ui)
            // Кнопка «Назад» браузера
            implementation(libs.navigation3.ui)
        }
    }
}

// Ключ карточек Google для сайта: GOOGLE_WEB_KEY в local.properties. Его видит каждый посетитель,
// поэтому он отдельный и в Google Cloud ограничен адресом сайта. Без ключа карточек на сайте нет.
val googleWebKey: Provider<String> = providers.environmentVariable("GOOGLE_WEB_KEY").orElse(
    providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText
        .map { text -> Properties().apply { load(text.reader()) }.getProperty("GOOGLE_WEB_KEY", "") },
).orElse("").map(String::trim)

tasks.withType<ProcessResources>().configureEach {
    val key = googleWebKey
    inputs.property("googleWebKey", key)
    filesMatching("index.html") {
        val value = key.get()
        require(Regex("[A-Za-z0-9_-]*").matches(value)) { "GOOGLE_WEB_KEY похож не на ключ Google" }
        filter { line -> line.replace("@GOOGLE_WEB_KEY@", value) }
    }
}
