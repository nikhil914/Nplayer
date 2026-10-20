plugins {
    alias(libs.plugins.chapter.android.library.compose)
}

android {
    namespace = "com.audio.nplayer.core.designsystem"
}

dependencies {
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.foundation)
    api(libs.androidx.compose.ui)
    implementation(libs.androidx.core.ktx)
    implementation(libs.coil.compose)
    implementation(libs.androidx.palette.ktx)
}
