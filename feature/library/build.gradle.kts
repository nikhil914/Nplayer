plugins {
    alias(libs.plugins.chapter.android.feature)
}

android {
    namespace = "com.audio.nplayer.feature.library"
}

dependencies {
    implementation(projects.core.datastore)
}
