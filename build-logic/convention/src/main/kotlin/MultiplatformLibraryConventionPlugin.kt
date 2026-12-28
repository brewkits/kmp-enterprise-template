import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Every shared library module: Android (AGP 9 `com.android.kotlin.multiplatform.library`),
 * iosArm64 and iosSimulatorArm64.
 *
 * A module only declares its namespace and its dependencies:
 * ```
 * plugins { id("kmp.multiplatform.library") }
 * kotlin {
 *     android { namespace = "com.kmp.base.feature.foo.impl" }
 *     sourceSets { commonMain.dependencies { ... } }
 * }
 * ```
 *
 * Source sets: `androidHostTest` (JVM tests, was `androidUnitTest`) and `androidDeviceTest`
 * (on-device tests, was `androidInstrumentedTest`).
 */
class MultiplatformLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
            val compileSdkVersion = libs
                .findVersion("android-compileSdk")
                .get()
                .requiredVersion
                .toInt()
            val compileSdkMinorVersion = libs
                .findVersion("android-compileSdkMinor")
                .get()
                .requiredVersion
                .toInt()
            val minSdkVersion = libs
                .findVersion("android-minSdk")
                .get()
                .requiredVersion
                .toInt()

            with(pluginManager) {
                apply("org.jetbrains.kotlin.multiplatform")
                apply("com.android.kotlin.multiplatform.library")
            }

            extensions.configure<KotlinMultiplatformExtension> {
                jvmToolchain(21)

                (this as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
                    compileSdk {
                        version = release(compileSdkVersion) { minorApiLevel = compileSdkMinorVersion }
                    }
                    minSdk = minSdkVersion
                    compilerOptions {
                        jvmTarget.set(JvmTarget.JVM_21)
                        freeCompilerArgs.add("-Xexplicit-api=warning")
                    }
                    // JVM tests. Android framework stubs return defaults instead of throwing,
                    // and resources are available to Robolectric and Roborazzi.
                    withHostTestBuilder {}.configure {
                        isReturnDefaultValues = true
                        isIncludeAndroidResources = true
                    }
                    // On-device tests for what a JVM cannot provide (real Android Keystore).
                    withDeviceTestBuilder {}.configure {
                        instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                    }
                    // Packages composeResources/ (strings, drawables) into the AAR. Off by default
                    // in the KMP library plugin; Compose Multiplatform resources need it.
                    androidResources { enable = true }
                    if (target.file("consumer-rules.pro").exists()) {
                        optimization { consumerKeepRules.file("consumer-rules.pro") }
                    }
                }

                targets.all {
                    if (this is org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget) {
                        binaries.all { freeCompilerArgs += "-Xbinary=gc=cms" }
                    }
                    compilations.all {
                        compileTaskProvider.configure {
                            compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")
                        }
                    }
                }

                iosArm64()
                iosSimulatorArm64()

                sourceSets.getByName("commonTest").dependencies {
                    implementation("org.jetbrains.kotlin:kotlin-test")
                    implementation(libs.findLibrary("kotlinx-coroutines-test").get())
                }
                // kotlin-test needs its JUnit flavour on the JVM; the KMP Android plugin does not
                // pick it automatically for the host tests.
                sourceSets.getByName("androidHostTest").dependencies {
                    implementation("org.jetbrains.kotlin:kotlin-test-junit")
                }
                // Robolectric runs on the manifest's target SDK, which the KMP library plugin sets
                // to compileSdk (37); Robolectric does not fully support it yet. Pin a default
                // for every host test; a test can still override it with @Config(sdk = ...).
                val robolectricConfig = layout.buildDirectory.dir("generated/robolectric")
                val writeRobolectricConfig = tasks.register("writeRobolectricConfig") {
                    val out = robolectricConfig
                    outputs.dir(out)
                    doLast {
                        out.get().file("robolectric.properties").asFile.apply {
                            parentFile.mkdirs()
                            writeText("sdk=$ROBOLECTRIC_SDK\n")
                        }
                    }
                }
                sourceSets.getByName("androidHostTest").resources.srcDir(writeRobolectricConfig)
            }

            // Robolectric reaches into java.io/java.lang internals (FileDescriptor, ...), which
            // JDK 17+ closes by default. AGP 8's unit-test tasks opened them; the KMP host-test
            // task does not.
            tasks.withType(org.gradle.api.tasks.testing.Test::class.java).configureEach {
                jvmArgs(
                    "--add-opens=java.base/java.io=ALL-UNNAMED",
                    "--add-opens=java.base/java.lang=ALL-UNNAMED",
                    "--add-opens=java.base/java.util=ALL-UNNAMED",
                )
            }
        }
    }
}

/** Android SDK level Robolectric simulates by default in host tests. */
private const val ROBOLECTRIC_SDK = 35
