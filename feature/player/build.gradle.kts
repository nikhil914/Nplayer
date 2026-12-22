plugins {
    alias(libs.plugins.chapter.android.feature)
}

android {
    namespace = "com.audio.nplayer.feature.player"
}

dependencies {
    implementation(projects.core.media)
    implementation(projects.core.database)
    implementation(projects.core.datastore)
    implementation(projects.core.transcript)
    implementation(libs.androidx.core.ktx)
}
