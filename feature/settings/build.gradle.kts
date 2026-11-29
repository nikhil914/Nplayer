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
    implementation(projects.core.remote)
    implementation(projects.core.media)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
}
