// Macrobenchmarks (startup, scroll) and the Baseline Profile generator for :composeApp.
//
// Run on a connected device or emulator (API 28+ recommended):
//   ./gradlew :benchmark:connectedBenchmarkAndroidTest
// They target the "benchmark" build type of :composeApp: release-like (minified, not
// debuggable) but signed with the debug key so it can be installed on a test device. It uses
// the offline demo backend, so results do not depend on the network.
plugins {
    // No versions: AGP and the Kotlin Gradle plugin are already on the build classpath
    // (via build-logic), and Gradle refuses a second, versioned request for them.
    id("com.android.test")
    // No org.jetbrains.kotlin.android: AGP 9 compiles Kotlin itself (built-in Kotlin).
}

android {
    namespace = "com.kmp.base.benchmark"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    targetProjectPath = ":androidApp"
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit.benchmark)
    implementation(libs.androidx.test.uiautomator)
}

// Only the benchmark variant is meaningful; it must not build against the debuggable app.
androidComponents {
    beforeVariants(selector().all()) { it.enable = it.buildType == "benchmark" }
}
