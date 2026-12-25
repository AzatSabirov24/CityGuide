plugins {
    alias(libs.plugins.cityguide.kmpCompose)
    alias(libs.plugins.kotlinSerialization)
}

// Сборка приложения: навигация между фичами и DI. Сами экраны живут в :app:features:*.
kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    android {
        androidResources {
            enable = true
        }
    }
    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            implementation(project(":app:core:network"))
            implementation(project(":app:features:cities"))
            implementation(project(":app:features:places"))
            implementation(project(":app:features:translator"))
            implementation(libs.compose.components.resources)
            implementation(libs.navigation3.ui)
            implementation(libs.multiplatform.settings)
            implementation(libs.lifecycle.viewmodelNavigation3)
        }
        jsMain.dependencies {
            implementation(libs.wrappers.browser)
        }
    }
}
