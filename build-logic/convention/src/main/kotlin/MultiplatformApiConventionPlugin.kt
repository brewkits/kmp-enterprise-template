import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

/**
 * Contract modules (`:feature:*:api`, the mini-app API): their public API is recorded in `api/`,
 * for Android and for the iOS targets, and `apiCheck` fails when it changes without `apiDump`.
 *
 * The Kotlin Gradle plugin does the work (`checkKotlinAbi`, `updateKotlinAbi`); the two short
 * names are the ones the hooks, the CI and the scripts have always used.
 */
class MultiplatformApiConventionPlugin : Plugin<Project> {
    @OptIn(ExperimentalAbiValidation::class)
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("kmp.multiplatform.library")
            extensions.configure<KotlinMultiplatformExtension> {
                abiValidation {
                    val check = tasks.register("apiCheck") {
                        group = "verification"
                        description = "Fails when the public API differs from the one recorded in api/."
                        dependsOn(checkTaskProvider)
                    }
                    tasks.register("apiDump") {
                        group = "verification"
                        description = "Records the current public API in api/."
                        dependsOn(updateTaskProvider)
                    }
                    tasks.named("check") { dependsOn(check) }
                }
            }
        }
    }
}
