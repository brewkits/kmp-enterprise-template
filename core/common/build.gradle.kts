plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    android {
        namespace = "com.kmp.base.core.common"
        lint {
            // FIX: Disable this detector to prevent crash with Kotlin 2.1.x metadata.
            // The current Lint version cannot read Metadata 2.1.0 (max 2.0.0 supported).
            disable += "FlowOperatorInvokedInComposition"
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.atomicfu)
            implementation(project(":core:telemetry"))
            // DeepLinkRouter.isSafeWebUrl, for links that arrive in server responses.
            implementation(project(":core:navigation"))
            api(libs.koin.core)
            api(libs.kotlinx.serialization.json)
            api(libs.androidx.room.runtime)
            api(libs.kmpworkmanager)
            api(project(":core:network"))
            api(project(":core:error"))
            api(project(":core:logger"))
            api(libs.androidx.lifecycle.viewmodel)
            api(libs.androidx.paging.common)
        }
        androidMain.dependencies {
            // Biometric authentication (Fingerprint / Face / Iris)
            implementation("androidx.biometric:biometric:1.1.0")
            // AppCompatDelegate for per-app language support
            implementation(libs.androidx.appcompat)
            // Play Integrity API for device attestation
            implementation(libs.play.integrity)
            // Play In-App Update (Flexible + Immediate update flows)
            implementation(libs.play.app.update)
            implementation(libs.play.app.update.ktx)
            // Play In-App Review (prompt user for App Store rating)
            implementation(libs.play.review)
            implementation(libs.play.review.ktx)
        }
        val androidHostTest by getting {
            dependencies {
                implementation(libs.robolectric)
                implementation(libs.androidx.test.core)
            }
        }
        // Run on a device or emulator: ./gradlew :<module>:connectedDebugAndroidTest
        androidDeviceTest.dependencies {
            implementation(libs.androidx.test.runner)
            implementation(libs.androidx.test.junit)
            implementation("org.jetbrains.kotlin:kotlin-test-junit")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.kotest.property)
            implementation(libs.kotest.assertions)
        }
    }
}
