import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Модуль фичи: Compose + сеть + Navigation 3.
 * Фичи не зависят друг от друга — их связывает только :app:shared.
 */
class FeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("cityguide.kmp.compose")
        // Ключи навигации @Serializable: back stack сохраняется через kotlinx.serialization
        pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")

        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.getByName("commonMain").dependencies {
                implementation(project(":core"))
                implementation(project(":app:core:network"))
                implementation(libs.library("navigation3-ui"))
                implementation(libs.library("lifecycle-viewmodelNavigation3"))
            }
        }
    }
}
