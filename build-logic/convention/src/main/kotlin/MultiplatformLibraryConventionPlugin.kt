import com.android.build.gradle.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class MultiplatformLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val libs = target.extensions.getByType<VersionCatalogsExtension>().named("libs")
            val compileSdkVersion = libs
                .findVersion("android-compileSdk")
                .get()
                .requiredVersion
                .toInt()
            with(pluginManager) {
                apply("com.android.library")
                apply("org.jetbrains.kotlin.multiplatform")
            }

            extensions.configure<KotlinMultiplatformExtension> {
                jvmToolchain(21)

                // 🚀 PERFORMANCE 10/10: Aggressive Native Optimization
                targets.all {
                    if (this is org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget) {
                        binaries.all {
                            freeCompilerArgs += "-Xbinary=gc=cms"
                        }
                    }
                }

                androidTarget {
                    compilations.all {
                        compileTaskProvider.configure {
                            compilerOptions {
                                jvmTarget.set(JvmTarget.JVM_21)
                                freeCompilerArgs.add("-Xexpect-actual-classes")
                                // 🚀 CLEANLINESS 10/10: Strict API mode (Warning if visibility is missing)
                                // Every public API must be intentional.
                                freeCompilerArgs.add("-Xexplicit-api=warning")
                            }
                        }
                    }
                }

                // iosX64 (Intel simulator) dropped: Compose Multiplatform 1.9+, androidx.lifecycle 2.10+,
                // androidx.paging 3.4+ and androidx.sqlite 2.7+ no longer publish that target — Apple
                // Silicon-only tooling across the ecosystem. iosArm64 (device) + iosSimulatorArm64 remain.
                iosArm64()
                iosSimulatorArm64()

                sourceSets.getByName("commonTest").dependencies {
                    implementation("org.jetbrains.kotlin:kotlin-test")
                    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
                }

                targets.all {
                    compilations.all {
                        compileTaskProvider.configure {
                            compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")
                        }
                    }
                }
            }

            extensions.configure<LibraryExtension> {
                compileSdk = compileSdkVersion
                defaultConfig {
                    minSdk = 26
                    // On-device tests (src/androidInstrumentedTest) for code that needs real
                    // Android Keystore / platform behaviour a JVM test cannot provide.
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                    // Auto-include consumer-rules.pro when the file exists in the module root.
                    // These rules propagate to any app that depends on this library AAR.
                    if (target.file("consumer-rules.pro").exists()) {
                        consumerProguardFiles("consumer-rules.pro")
                    }
                }
                // 🚀 MAINTAINABILITY 10/10: Mandatory Resource Prefix
                resourcePrefix = project.name.replace("-", "_") + "_"

                compileOptions {
                    sourceCompatibility = org.gradle.api.JavaVersion.VERSION_21
                    targetCompatibility = org.gradle.api.JavaVersion.VERSION_21
                }
            }
        }
    }
}
