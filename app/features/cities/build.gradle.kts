plugins {
    alias(libs.plugins.cityguide.feature)
}

kotlin {
    sourceSets {
        commonTest.dependencies { implementation(libs.kotlinx.coroutinesTest) }
    }
}
