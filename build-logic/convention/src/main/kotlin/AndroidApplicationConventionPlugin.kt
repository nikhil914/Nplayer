import com.android.build.api.dsl.ApplicationExtension
import com.audio.nplayer.buildlogic.configureAndroidApplication
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `chapter.android.application` — the :app module (AGP 9 built-in Kotlin, no kotlin-android plugin). */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        extensions.configure<ApplicationExtension> { configureAndroidApplication(this) }
    }
}
