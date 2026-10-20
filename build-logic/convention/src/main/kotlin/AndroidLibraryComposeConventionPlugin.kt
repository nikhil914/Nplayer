import com.android.build.api.dsl.LibraryExtension
import com.audio.nplayer.buildlogic.configureCompose
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `chapter.android.library.compose` */
class AndroidLibraryComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("chapter.android.library")
        extensions.configure<LibraryExtension> { buildFeatures.compose = true }
        configureCompose()
    }
}
