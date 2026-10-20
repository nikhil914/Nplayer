package com.audio.nplayer.buildlogic

import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

/** Shared Compose setup for application and library modules. */
internal fun Project.configureCompose() {
    pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

    dependencies {
        val bom = platform(libs.lib("androidx-compose-bom"))
        add("implementation", bom)
        add("androidTestImplementation", bom)
        add("implementation", libs.findBundle("compose-core").get())
        add("debugImplementation", libs.lib("androidx-compose-ui-tooling"))
        add("androidTestImplementation", libs.lib("androidx-compose-ui-test-junit4"))
        add("debugImplementation", libs.lib("androidx-compose-ui-test-manifest"))
    }

    extensions.configure<ComposeCompilerGradlePluginExtension> {
        stabilityConfigurationFiles.add(
            rootProject.layout.projectDirectory.file("compose_compiler_config.conf"),
        )
        // ./gradlew assembleRelease -PcomposeReports=true  → build/compose-reports
        if (providers.gradleProperty("composeReports").orNull == "true") {
            reportsDestination.set(layout.buildDirectory.dir("compose-reports"))
            metricsDestination.set(layout.buildDirectory.dir("compose-metrics"))
        }
    }
}
