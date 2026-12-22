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
    runtimeOnly(libs.postgresql)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.kotlin.testJunit)
}

// Импорт мест из OpenStreetMap в базу: ./gradlew :server:importOsm
// Города берутся из таблицы cities; IMPORT_CITY=bangkok — импорт одного города.
tasks.register<JavaExec>("importOsm") {
    group = "application"
    description = "Imports places from OpenStreetMap (Overpass API) into the database"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "com.ascoding.cityguide.osm.ImportOsmKt"
}
