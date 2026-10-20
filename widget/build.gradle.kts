plugins {
    alias(libs.plugins.chapter.android.library.compose)
}

android {
    namespace = "com.audio.nplayer.widget"
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
}
