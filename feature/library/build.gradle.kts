plugins {
    alias(libs.plugins.chapter.android.feature)
}

android {
    namespace = "com.audio.nplayer.feature.library"
}

dependencies {
    implementation(projects.core.datastore)
    implementation(projects.core.database)
    implementation(projects.core.scanner)
    implementation(projects.core.media)
    implementation(projects.core.remote)
}
