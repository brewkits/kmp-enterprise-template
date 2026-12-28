plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    android {
        namespace = "com.kmp.base.feature.authotp.api"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(project(":core:common"))
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}

