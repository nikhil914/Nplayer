import java.util.Properties

plugins {
    alias(libs.plugins.chapter.android.application.compose)
    alias(libs.plugins.chapter.hilt)
    alias(libs.plugins.kotlin.serialization)
}

val ciBuildNumber: Int? = providers.gradleProperty("ciBuildNumber").orNull?.toIntOrNull()

val releaseVersionName: String = Properties()
    .apply { rootProject.file("version.properties").inputStream().use(::load) }
    .getProperty("versionName")

// major * 10000 + minor * 100 + patch, so the Play versionCode only grows with the version.
val releaseVersionCode: Int = releaseVersionName.split(".").map(String::toInt).let { (major, minor, patch) ->
    require(minor < 100 && patch < 100) { "minor and patch must be below 100: $releaseVersionName" }
    major * 10000 + minor * 100 + patch
}

// Upload key from a git-ignored keystore.properties (local) or CHAPTER_UPLOAD_* variables (CI).
// Null unless all four values are set.
val uploadKey: Map<String, String>? = run {
    val file = rootProject.file("keystore.properties")
    val props = Properties().apply { if (file.exists()) file.inputStream().use(::load) }
    val keys = mapOf(
        "storeFile" to "CHAPTER_UPLOAD_STORE_FILE",
        "storePassword" to "CHAPTER_UPLOAD_STORE_PASSWORD",
        "keyAlias" to "CHAPTER_UPLOAD_KEY_ALIAS",
        "keyPassword" to "CHAPTER_UPLOAD_KEY_PASSWORD",
    )
    keys.mapValues { (key, env) -> props.getProperty(key) ?: providers.environmentVariable(env).orNull }
        .takeIf { values -> values.values.all { !it.isNullOrBlank() } }
        ?.mapValues { it.value!! }
}

android {
    namespace = "com.audio.nplayer"

    defaultConfig {
        applicationId = "com.audio.nplayer"
        versionCode = releaseVersionCode
        versionName = releaseVersionName
        testInstrumentationRunner = "com.audio.nplayer.HiltTestRunner"
    }

    signingConfigs {
        if (uploadKey != null) {
            create("release") {
                storeFile = rootProject.file(uploadKey.getValue("storeFile"))
                storePassword = uploadKey.getValue("storePassword")
                keyAlias = uploadKey.getValue("keyAlias")
                keyPassword = uploadKey.getValue("keyPassword")
            }
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            optimization {
                enable = true
            }
            // Signed with the upload key when one is configured, otherwise left unsigned.
            // Never falls back to the debug key.
            signingConfig = signingConfigs.findByName("release")
        }
    }
}

// Debug builds keep the CI run number in their version so Obtainium sees every main build as an
// update: versionCode 1000 + run, versionName <release version>.<run>.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        val run = ciBuildNumber ?: return@onVariants
        variant.outputs.forEach { output ->
            output.versionCode.set(1000 + run)
            output.versionName.set("$releaseVersionName.$run")
        }
    }
}

// An upload to Play must be signed with the upload key: from keystore.properties / CHAPTER_UPLOAD_*,
// or injected by Android Studio's Generate Signed App Bundle wizard.
val studioSigning = providers.gradleProperty("android.injected.signing.store.file").isPresent
tasks.matching { it.name == "bundleRelease" }.configureEach {
    val signed = uploadKey != null || studioSigning
    doFirst {
        if (!signed) {
            throw GradleException(
                "bundleRelease needs the upload key: set keystore.properties or the CHAPTER_UPLOAD_* variables.",
            )
        }
    }
}

dependencies {
    implementation(projects.core.designsystem)
    implementation(projects.core.model)
    implementation(projects.core.datastore)
    implementation(projects.core.database)
    implementation(projects.core.media)
    implementation(projects.core.scanner)
    implementation(projects.core.remote)

    implementation(projects.feature.home)
    implementation(projects.feature.library)
    implementation(projects.feature.book)
    implementation(projects.feature.player)
    implementation(projects.feature.settings)
    implementation(projects.widget)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    implementation(libs.play.app.update)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(projects.core.transcript)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.media3.session)
    androidTestImplementation(libs.androidx.work.runtime.ktx)
    androidTestImplementation(libs.androidx.media3.exoplayer)
    androidTestImplementation(libs.androidx.room.runtime)
    androidTestImplementation(libs.kotlinx.coroutines.android)
}
