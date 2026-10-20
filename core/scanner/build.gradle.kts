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
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.androidx.media3.inspector)
    implementation(libs.androidx.media3.exoplayer)
}
