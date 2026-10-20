plugins {
    alias(libs.plugins.chapter.android.library)
    alias(libs.plugins.chapter.hilt)
}

android {
    namespace = "com.audio.nplayer.core.media"
}

dependencies {
    api(projects.core.model)
    implementation(libs.kotlinx.coroutines.android)
    // Media3 (exoplayer, session, common-ktx) is wired in M3 together with PlaybackService.
}
