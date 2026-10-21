plugins {
    alias(libs.plugins.chapter.android.feature)
}

android {
    namespace = "com.audio.nplayer.feature.book"
}

dependencies {
    implementation(projects.core.database)
    implementation(projects.core.media)
    implementation(projects.core.scanner)
    implementation(projects.core.remote)
}
