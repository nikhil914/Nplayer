plugins {
    alias(libs.plugins.chapter.android.library)
    alias(libs.plugins.chapter.android.room)
    alias(libs.plugins.chapter.hilt)
}

android {
    namespace = "com.audio.nplayer.core.database"
}

dependencies {
    api(projects.core.model)
}
