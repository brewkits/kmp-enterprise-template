plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
}

kotlin {
    androidTarget {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
                }
            }
        }
    }
    jvmToolchain(21)

    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":core:common"))
            api(project(":core:navigation"))

            // 🚀 AGGREGATION POINT: di-aggregator is the ONLY place that depends on :impl
            // Any change here will NOT trigger a full recompilation of composeApp logic.
            implementation(project(":feature:user:impl"))
            implementation(project(":feature:login:impl"))
            implementation(project(":feature:settings:impl"))
            implementation(project(":feature:market:impl"))
            implementation(project(":feature:portfolio:impl"))
            implementation(project(":feature:auth-otp:impl"))
            implementation(project(":feature:onboarding:impl"))
            implementation(project(":feature:synergy-demo:impl"))

            // 🚀 MINI-APP ECOSYSTEM
            implementation(project(":core:miniapp-api"))
            implementation(project(":core:miniapp-runtime"))
            implementation(project(":mini_apps:booking:impl"))

            implementation(libs.koin.core)
        }
    }
}

android {
    namespace = "com.kmp.base.feature.di"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}
