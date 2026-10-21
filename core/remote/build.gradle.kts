plugins {
    alias(libs.plugins.chapter.android.library)
    alias(libs.plugins.chapter.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.audio.nplayer.core.remote"
}

dependencies {
    api(projects.core.model)
    implementation(projects.core.database)
    implementation(projects.core.media)
    implementation(projects.core.scanner)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
}
