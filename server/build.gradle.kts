import java.util.Properties

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.kotlinSerialization)
}

group = "com.ascoding.cityguide"
version = "1.0.0"
application {
    mainClass = "com.ascoding.cityguide.ApplicationKt"
}

// Ключи Google лежат в local.properties, его нет в git; переменные окружения важнее
val localProperties = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText
tasks.named<JavaExec>("run") {
    listOf("GOOGLE_PLACES_KEY", "GOOGLE_TRANSLATE_KEY").forEach { name ->
        val key = providers.environmentVariable(name).orElse(
            localProperties.map { text -> Properties().apply { load(text.reader()) }.getProperty(name, "") },
        )
        environment(name, key.getOrElse(""))
    }
}

dependencies {
    api(project(":core"))
    implementation(libs.logback)
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    implementation(libs.ktor.serverContentNegotiation)
    implementation(libs.ktor.serverCors)
    implementation(libs.ktor.serializationKotlinxJson)
    implementation(libs.ktor.clientCio)
    implementation(libs.ktor.clientJava)
    implementation(libs.ktor.clientContentNegotiation)
    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.javaTime)
    implementation(libs.flyway.core)
    runtimeOnly(libs.flyway.postgresql)
    implementation(libs.hikari)
    // Отличает мобильные номера от городских для WhatsApp и Telegram
    implementation(libs.libphonenumber)
    runtimeOnly(libs.postgresql)
    // Только для импорта: читает файлы Overture Maps
    runtimeOnly(libs.duckdb)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.kotlin.testJunit)
}

// Импорт мест из OpenStreetMap и Overture Maps в базу: ./gradlew :server:importOsm
// Города берутся из таблицы cities; IMPORT_CITY=bangkok — импорт одного города.
tasks.register<JavaExec>("importOsm") {
    group = "application"
    description = "Imports places from OpenStreetMap and Overture Maps into the database"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "com.ascoding.cityguide.osm.ImportOsmKt"
}
