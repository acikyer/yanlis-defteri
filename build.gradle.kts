import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import io.gitlab.arturbosch.detekt.getSupportedKotlinVersion
import org.jlleitschuh.gradle.ktlint.KtlintExtension

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.ktlint) apply false
}

val ktlintVersion = libs.versions.ktlint.get()
val detektPluginId =
    libs.plugins.detekt
        .get()
        .pluginId
val ktlintPluginId =
    libs.plugins.ktlint
        .get()
        .pluginId

allprojects {
    apply(plugin = detektPluginId)
    apply(plugin = ktlintPluginId)

    extensions.configure<DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        source.setFrom("src")
    }
    extensions.configure<KtlintExtension> {
        version.set(ktlintVersion)
    }
    // detekt, derlendiği Kotlin sürümünden başkasıyla çalışmaz.
    configurations.matching { it.name == "detekt" }.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin") useVersion(getSupportedKotlinVersion())
        }
    }
}
