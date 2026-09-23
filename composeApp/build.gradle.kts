import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.skie)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.dependencyGuard)

    // 🛡️ Firebase Infrastructure
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
    id("com.google.firebase.appdistribution")
}

kotlin {
    androidTarget {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_21)
                }
            }
        }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
            export(project(":core:common"))
            export(project(":core:navigation"))
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.androidx.appcompat)
            implementation(libs.androidx.activity.compose)
            implementation(libs.compose.ui.tooling.preview)
            implementation(libs.koin.android)
            implementation(libs.kmpworkmanager)
            implementation(libs.androidx.paging.compose)

            // 🛡️ Firebase Services (Android Only)
            implementation(project.dependencies.platform("com.google.firebase:firebase-bom:33.1.0"))
            implementation("com.google.firebase:firebase-messaging")
            implementation("com.google.firebase:firebase-crashlytics")
            implementation("com.google.firebase:firebase-analytics")
            implementation("com.google.firebase:firebase-config")
        }
        commonMain.dependencies {
            api(project(":core:common"))
            api(project(":core:navigation"))
            implementation(project(":core:ui"))
            implementation(project(":core:storage"))
            implementation(project(":core:logger"))
            implementation(project(":core:error"))
            implementation(project(":core:feature-toggles"))
            implementation(project(":core:database"))
            implementation(project(":core:telemetry"))
            implementation(project(":core:notifications"))
            implementation(project(":core:miniapp-api"))
            implementation(project(":core:miniapp-runtime"))

            implementation(project(":feature:user:api"))
            implementation(project(":feature:login:api"))
            implementation(project(":feature:settings:api"))
            implementation(project(":feature:market:api"))
            implementation(project(":feature:portfolio:api"))
            implementation(project(":feature:synergy-demo:api"))

            // 🚀 BUILD ISOLATION: di-aggregator is the only module that assembly implementation layers.
            implementation(project(":feature:di-aggregator"))

            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)

            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.runtime)
            implementation(libs.androidx.navigation.compose)

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.json)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.client.auth)

            implementation(libs.compose.materialIcons)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.atomicfu)

            // Room KMP
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite.bundled)

            // Paging KMP
            implementation(libs.androidx.paging.common)

            // Work Manager
            implementation(libs.kmpworkmanager)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.kmpworkmanager)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlin:kotlin-test")
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.koin.test)
            implementation(libs.kotlinx.collections.immutable)
            implementation(libs.turbine)
            implementation(libs.kotest.property)
            implementation(libs.kotest.assertions)
        }
        androidUnitTest.dependencies {
            implementation(libs.androidx.test.core)
            implementation(libs.androidx.test.junit)
            implementation(libs.androidx.compose.ui.test.junit4)
            implementation(libs.robolectric)
            implementation(libs.roborazzi)
            implementation(libs.roborazzi.compose)
            implementation(libs.roborazzi.junit.rule)
            implementation(libs.mockk)

            // Required for visual/integration tests of feature screens
            implementation(project(":feature:login:impl"))
            implementation(project(":feature:market:impl"))
            implementation(project(":feature:portfolio:impl"))
            implementation(project(":feature:settings:impl"))
        }
    }
}

android {
    namespace = "com.kmp.base"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.kmp.base"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"

        // SSL Certificate Pins — read priority: env var (CI) → local.properties → gradle.properties
        // CI:    export SSL_PIN_1="sha256/..."   export SSL_PIN_2="sha256/..."
        // Local: add ssl.pin1 / ssl.pin2 to local.properties (gitignored)
        val sslPin1 = System.getenv("SSL_PIN_1")
            ?: (project.findProperty("ssl.pin1") as? String)
            ?: "sha256/PLACEHOLDER_NOT_CONFIGURED="
        val sslPin2 = System.getenv("SSL_PIN_2")
            ?: (project.findProperty("ssl.pin2") as? String)
            ?: "sha256/PLACEHOLDER_NOT_CONFIGURED="
        buildConfigField("String", "SSL_PIN_1", "\"$sslPin1\"")
        buildConfigField("String", "SSL_PIN_2", "\"$sslPin2\"")
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }
    signingConfigs {
        create("release") {
            // Priority: CI env vars → local.properties → gradle.properties
            // CI: export KEYSTORE_FILE=/path/to/keystore.jks
            //     export KEYSTORE_PASSWORD=... KEY_ALIAS=... KEY_PASSWORD=...
            // Local: add keystore.file / keystore.password / key.alias / key.password to local.properties
            storeFile = (System.getenv("KEYSTORE_FILE")
                ?: (project.findProperty("keystore.file") as? String))
                ?.let { file(it) }
            storePassword = System.getenv("KEYSTORE_PASSWORD")
                ?: (project.findProperty("keystore.password") as? String)
            keyAlias = System.getenv("KEY_ALIAS")
                ?: (project.findProperty("key.alias") as? String)
            keyPassword = System.getenv("KEY_PASSWORD")
                ?: (project.findProperty("key.password") as? String)
        }
    }
    buildTypes {
        getByName("debug") {
            // Firebase App Distribution — distributes debug APKs to internal testers automatically
            // when CI merges to main. Auth via GOOGLE_APPLICATION_CREDENTIALS env var (Service Account).
            // App ID: Firebase Console → Project Settings → Your Apps → App ID
            //   Set as FIREBASE_APP_ID in GitHub Secrets, or firebase.app.id in local.properties.
            configure<com.google.firebase.appdistribution.gradle.AppDistributionExtension> {
                artifactType = "APK"
                groups = "internal-qa"
                releaseNotesFile = "changelog.txt"
                val appId = System.getenv("FIREBASE_APP_ID")
                    ?: (project.findProperty("firebase.app.id") as? String)
                if (appId != null) this.appId = appId
            }
        }
        getByName("release") {
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    dependencies {
        implementation(libs.kmpworkmanager)
        // Leak detection in debug builds only — auto-initializes via ContentProvider, no manual setup needed.
        // Displays leak traces in logcat and notification. Never include in release builds.
        debugImplementation(libs.leakcanary.android)
    }

    lint {
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        disable.add("RememberInComposition")
        disable.add("FrequentlyChangingValue")
        abortOnError = false
        checkReleaseBuilds = false
    }
}

composeCompiler {
    // 🚀 BUG FIX: Use new featureFlags API for Strong Skipping
    featureFlags.set(setOf(org.jetbrains.kotlin.compose.compiler.gradle.ComposeFeatureFlag.StrongSkipping))
    reportsDestination.set(layout.buildDirectory.dir("compose_compiler"))
}

// Dependency Guard — tracks all resolved dependencies for the release configuration.
// Fails CI if dependencies change without an explicit baseline update.
// Run `./gradlew dependencyGuardBaseline` to regenerate baselines after an intentional update.
// Baselines are stored in composeApp/dependencies/ and committed to git.
dependencyGuard {
    configuration("releaseRuntimeClasspath")
}

// Firebase is declared inside androidMain.dependencies above.
// No additional root-level dependencies block needed.

