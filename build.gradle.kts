import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.DetektExtension
import org.jlleitschuh.gradle.ktlint.KtlintExtension

plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
}

// Every module's Kotlin and Gradle scripts follow the official Kotlin coding conventions: ktlint checks formatting
// (rules in .editorconfig, plus the Compose rules), Detekt checks naming, idioms and likely bugs
// (config/detekt/detekt.yml). Neither keeps a baseline, so every finding fails the build.
val ktlintVersion = libs.versions.ktlint.get()
val composeRules = libs.composeRules.ktlint
val detektConfig = layout.projectDirectory.file("config/detekt/detekt.yml")

allprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    apply(plugin = "dev.detekt")

    configure<KtlintExtension> {
        version.set(ktlintVersion)
        filter {
            // Compose Resources and other generators write into build/; only hand-written code is checked.
            exclude { it.file.path.contains("${File.separator}build${File.separator}") }
        }
    }
    dependencies {
        add("ktlintRuleset", composeRules)
    }

    configure<DetektExtension> {
        buildUponDefaultConfig.set(true)
        config.setFrom(detektConfig)
        parallel.set(true)
        // Every source set of every target, tests included, and this module's build script.
        source.setFrom(
            fileTree("src") { include("**/*.kt") },
            fileTree(".") { include("*.gradle.kts") },
        )
    }
}

// One entry point for local runs and CI: all ktlint checks and the Detekt analysis of every module.
tasks.register("lintKotlin") {
    group = "verification"
    description = "Checks all Kotlin sources and build scripts against the project's Kotlin conventions."
    for (module in allprojects) {
        dependsOn(module.tasks.matching { it.name == "ktlintCheck" })
        dependsOn(module.tasks.withType<Detekt>().matching { it.name == "detekt" })
    }
}
