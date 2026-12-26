import org.jetbrains.kotlin.gradle.dsl.JvmTarget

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
    implementation(project(":core"))
    implementation(project(":app:core:network"))
    // Карта, маршрут и слежение — те же, что в телефоне
    implementation(project(":app:features:places"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodelCompose)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(libs.wear.composeMaterial3)
    // Принимает место, отправленное с телефона
    implementation(libs.playServices.wearable)

    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.kotlinx.coroutinesTest)
}

android {
    namespace = "com.ascoding.cityguide.wear"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        // Тот же, что у телефона: магазин считает их одним приложением
        applicationId = "com.ascoding.cityguide"
        // Wear OS 3
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        // Часов на x86 нет, а движок карты большой
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }
    // Иконка, название и доступ к локальному серверу — общие с телефоном
    sourceSets.named("main") { res.directories.add("../androidApp/src/main/res") }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            // ponytail: debug-ключ, чтобы ставить release на свои часы; для Google Play нужен отдельный
            signingConfig = signingConfigs.getByName("debug")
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
