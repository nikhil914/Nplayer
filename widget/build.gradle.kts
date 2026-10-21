plugins {
    alias(libs.plugins.chapter.android.library.compose)
    alias(libs.plugins.chapter.hilt)
}

android {
    namespace = "com.audio.nplayer.widget"
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.media)
    implementation(projects.core.datastore)
    implementation(projects.core.designsystem)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.media3.session)
    implementation(libs.kotlinx.coroutines.android)
}
