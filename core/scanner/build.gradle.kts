plugins {
    alias(libs.plugins.chapter.android.library)
    alias(libs.plugins.chapter.hilt)
}

android {
    namespace = "com.audio.nplayer.core.scanner"
}

dependencies {
    api(projects.core.model)
    implementation(projects.core.database)
    implementation(libs.kotlinx.coroutines.android)
    // WorkManager, Media3 metadata extraction and SAF queries are added in M2.
}
