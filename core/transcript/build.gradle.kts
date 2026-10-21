plugins {
    alias(libs.plugins.chapter.android.library)
    alias(libs.plugins.chapter.hilt)
}

android {
    namespace = "com.audio.nplayer.core.transcript"
}

dependencies {
    api(projects.core.model)
    implementation(projects.core.database)
    implementation(projects.core.scanner)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
}
