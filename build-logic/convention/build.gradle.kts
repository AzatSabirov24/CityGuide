plugins {
    `kotlin-dsl`
}

dependencies {
    // compileOnly: сами плагины подключает корневой build.gradle.kts,
    // здесь они нужны только чтобы скомпилировать код convention-плагинов.
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.composeCompiler.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = libs.plugins.cityguide.kmpLibrary.get().pluginId
            implementationClass = "KmpLibraryConventionPlugin"
        }
        register("kmpCompose") {
            id = libs.plugins.cityguide.kmpCompose.get().pluginId
            implementationClass = "KmpComposeConventionPlugin"
        }
        register("feature") {
            id = libs.plugins.cityguide.feature.get().pluginId
            implementationClass = "FeatureConventionPlugin"
        }
    }
}
