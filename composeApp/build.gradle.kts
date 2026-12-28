plugins {
    // Shared app code: Compose UI, DI graph, platform glue and the iOS framework. The Android
    // application itself is :androidApp (AGP 9 keeps com.android.application out of KMP modules).
    id("kmp.multiplatform.library")
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.skie)
}

kotlin {
    android {
        // Not "com.kmp.base": that is :androidApp's namespace (and its BuildConfig package).
        namespace = "com.kmp.base.shared"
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

            // Firebase Services (Android Only)
            implementation(project.dependencies.platform(libs.firebase.bom))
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
            implementation(project(":feature:showcase:api"))
            implementation(project(":feature:wallet:api"))
            implementation(project(":feature:store:api"))
            implementation(project(":feature:synergy-demo:api"))

            // BUILD ISOLATION: di-aggregator is the only module that assembly implementation layers.
            implementation(project(":feature:di-aggregator"))

            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)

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
        androidHostTest.dependencies {
            implementation(libs.androidx.test.core)
            implementation(libs.androidx.test.junit)
            implementation(libs.androidx.compose.ui.test.junit4)
            implementation(libs.androidx.compose.ui.test.manifest)
            implementation(libs.robolectric)
            implementation(libs.roborazzi)
            implementation(libs.roborazzi.compose)
            implementation(libs.roborazzi.junit.rule)
            implementation(libs.mockk)

            // Required for visual/integration tests of feature screens
            implementation(project(":feature:login:impl"))
            implementation(project(":feature:market:impl"))
            implementation(project(":feature:user:impl"))
            implementation(project(":feature:wallet:impl"))
            implementation(libs.json.schema.validator)
            implementation(project(":feature:portfolio:impl"))
            implementation(project(":feature:settings:impl"))
        }
    }
}
