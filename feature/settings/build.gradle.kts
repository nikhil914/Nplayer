plugins {
    alias(libs.plugins.chapter.android.feature)
}

android {
    namespace = "com.audio.nplayer.feature.settings"
}

dependencies {
    implementation(projects.core.datastore)
}
