plugins {
    alias(libs.plugins.chapter.android.feature)
}

android {
    namespace = "com.audio.nplayer.feature.settings"
}

dependencies {
    implementation(projects.core.datastore)
    implementation(projects.core.database)
    implementation(projects.core.scanner)
}
