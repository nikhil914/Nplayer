plugins {
    alias(libs.plugins.chapter.android.application.compose)
    alias(libs.plugins.chapter.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.audio.nplayer"

    defaultConfig {
        applicationId = "com.audio.nplayer"
        versionCode = 18
        versionName = "0.16.0-m16"
        testInstrumentationRunner = "com.audio.nplayer.HiltTestRunner"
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
            // Debug-signed so CI can produce an installable release APK; replace before publishing.
            signingConfig = signingConfigs.getByName("debug")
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
