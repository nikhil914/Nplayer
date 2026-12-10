package com.audio.nplayer.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.dsl.Lint
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

private val JAVA_VERSION = JavaVersion.VERSION_17

internal fun Project.configureAndroidApplication(extension: ApplicationExtension) {
    extension.apply {
        compileSdk {
            version = release(libs.intVersion("compileSdk")) {
                minorApiLevel = libs.intVersion("compileSdkMinor")
            }
        }
        defaultConfig {
            minSdk = libs.intVersion("minSdk")
            targetSdk = libs.intVersion("targetSdk")
            testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            vectorDrawables.useSupportLibrary = false
        }
        compileOptions {
            sourceCompatibility = JAVA_VERSION
            targetCompatibility = JAVA_VERSION
        }
        // 16 KB page-size compliance: keep native libs uncompressed & page-aligned in the APK.
        packaging {
            jniLibs.useLegacyPackaging = false
            resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*")
        }
        lint.configureLint()
    }
    configureKotlin()
}

internal fun Project.configureAndroidLibrary(extension: LibraryExtension) {
    extension.apply {
        compileSdk {
            version = release(libs.intVersion("compileSdk")) {
                minorApiLevel = libs.intVersion("compileSdkMinor")
            }
        }
        defaultConfig {
            minSdk = libs.intVersion("minSdk")
            testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            consumerProguardFiles("consumer-rules.pro")
        }
        testOptions.targetSdk = libs.intVersion("targetSdk")
        lint.targetSdk = libs.intVersion("targetSdk")
        compileOptions {
            sourceCompatibility = JAVA_VERSION
            targetCompatibility = JAVA_VERSION
        }
        lint.configureLint()
    }
    configureKotlin()
}

internal fun Project.configureJvmLibrary() {
    extensions.configure<JavaPluginExtension> {
        sourceCompatibility = JAVA_VERSION
        targetCompatibility = JAVA_VERSION
    }
    configureKotlin()
}

private fun Lint.configureLint() {
    abortOnError = true
    checkReleaseBuilds = true
    // Version-bump nags are handled by the catalog review, not by CI failures.
    disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
}

private fun Project.configureKotlin() {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            allWarningsAsErrors.set(providers.gradleProperty("warningsAsErrors").map(String::toBoolean).orElse(false))
        }
    }
}
