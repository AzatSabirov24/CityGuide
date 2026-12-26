import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":app:shared"))
    implementation(project(":app:core:network"))
    // Связь с часами: протокол и кнопка часов живут в фиче мест
    implementation(project(":app:features:places"))
    implementation(libs.playServices.wearable)
    implementation(libs.kotlinx.coroutinesPlayServices)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(libs.google.places)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

// Ключ Google лежит в local.properties, его нет в git. Без него приложение собирается, но без карточек Google
val googlePlacesKey: String = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText
    .map { text -> Properties().apply { load(text.reader()) }.getProperty("GOOGLE_PLACES_KEY", "") }
    .getOrElse("")

android {
    namespace = "com.ascoding.cityguide"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.ascoding.cityguide"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "GOOGLE_PLACES_KEY", "\"$googlePlacesKey\"")
        // Телефонов на x86 почти нет, а эмуляторы на Mac с Apple Silicon — arm64.
        // Движок карты для x86 добавлял к APK ~25 МБ
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            // ponytail: debug-ключ, чтобы ставить release на свой телефон; для Google Play нужен отдельный
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}
