import com.android.build.api.dsl.ApplicationExtension
import com.audio.nplayer.buildlogic.configureCompose
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `chapter.android.application.compose` */
class AndroidApplicationComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("chapter.android.application")
        extensions.configure<ApplicationExtension> { buildFeatures.compose = true }
        configureCompose()
    }
}
