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
    // Токен Hugging Face нужен, когда город добавляют из приложения: импорт идёт прямо на сервере
    listOf("GOOGLE_PLACES_KEY", "GOOGLE_TRANSLATE_KEY", "HF_TOKEN").forEach { name -> environment(name, secret(name)) }
}

/** Переменная окружения, иначе значение из local.properties. HF_TOKEN ещё ищется в файле, который пишет huggingface-cli. */
fun secret(name: String): String {
    val fromProperties = localProperties.map { text -> Properties().apply { load(text.reader()) }.getProperty(name, "") }
    val value = providers.environmentVariable(name).orElse(fromProperties).getOrElse("")
    if (value.isNotBlank() || name != "HF_TOKEN") return value
    val tokenFile = rootProject.layout.projectDirectory.file("${System.getProperty("user.home")}/.cache/huggingface/token")
    return providers.fileContents(tokenFile).asText.getOrElse("").trim()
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
    // Только для импорта: читает файлы Overture Maps и Foursquare
    runtimeOnly(libs.duckdb)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.kotlin.testJunit)
}

// Импорт мест из OpenStreetMap, Overture Maps и Foursquare в базу: ./gradlew :server:importOsm
// Города берутся из таблицы cities; IMPORT_CITY=bangkok — импорт одного города.
tasks.register<JavaExec>("importOsm") {
    group = "application"
    description = "Imports places from OpenStreetMap, Overture Maps and Foursquare into the database"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "com.ascoding.cityguide.osm.ImportOsmKt"
    environment("HF_TOKEN", secret("HF_TOKEN"))
}
