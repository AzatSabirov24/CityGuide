import java.util.Properties

plugins {
    alias(libs.plugins.cityguide.kmpLibrary)
}

// Адрес сервера для release-сборок всех платформ: SERVER_URL=https://api.example.com в local.properties
// или в переменной окружения (она важнее). Debug-сборки и пустой SERVER_URL — сервер на этом компьютере.
val localProperties = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText
val serverUrl: Provider<String> = providers.environmentVariable("SERVER_URL").orElse(
    localProperties.map { text -> Properties().apply { load(text.reader()) }.getProperty("SERVER_URL", "") },
).orElse("").map(String::trim)

val generateServerConfig = tasks.register("generateServerConfig") {
    val url = serverUrl
    val outputDir = layout.buildDirectory.dir("generated/serverConfig/kotlin")
    inputs.property("serverUrl", url)
    outputs.dir(outputDir)
    doLast {
        val value = url.get().removeSuffix("/")
        require(value.isEmpty() || Regex("""https?://[^\s"'\\$]+""").matches(value)) {
            "SERVER_URL должен выглядеть как https://api.example.com, а не '$value'"
        }
        val file = outputDir.get().file("com/ascoding/cityguide/core/network/ServerConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package com.ascoding.cityguide.core.network
            |
            |// Сгенерировано из SERVER_URL задачей generateServerConfig, не редактировать.
            |internal const val CONFIGURED_SERVER_URL: String = "$value"
            |
            """.trimMargin(),
        )
    }
}

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(generateServerConfig)
        }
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
