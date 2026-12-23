import kotlinx.validation.ApiValidationExtension
import kotlinx.validation.ExperimentalBCVApi
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Contract modules (`:feature:*:api`, the mini-app API): their public API is recorded in
 * `api/<module>.klib.api` and `apiCheck` fails when it changes without `apiDump`.
 *
 * The dump comes from the Kotlin/Native (klib) targets. The JVM dump that BCV used to write
 * (`api/api.api`) cannot be produced for the AGP 9 `com.android.kotlin.multiplatform.library`
 * target: BCV only reads JVM-style Android targets (KT-85950, fix expected in Kotlin 2.4.20).
 * The klib dump covers everything declared in commonMain, which is where these contracts
 * live; what it does not see is public API declared only in androidMain.
 */
class MultiplatformApiConventionPlugin : Plugin<Project> {
    @OptIn(ExperimentalBCVApi::class)
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("kmp.multiplatform.library")
            pluginManager.apply("org.jetbrains.kotlinx.binary-compatibility-validator")
            extensions.configure<ApiValidationExtension> {
                klib {
                    enabled = true
                }
            }
        }
    }
}
