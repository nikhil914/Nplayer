import com.audio.nplayer.buildlogic.configureJvmLibrary
import com.audio.nplayer.buildlogic.lib
import com.audio.nplayer.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** `chapter.jvm.library` — pure Kotlin modules (no Android framework). */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        configureJvmLibrary()
        dependencies {
            add("testImplementation", libs.lib("junit4"))
        }
    }
}
