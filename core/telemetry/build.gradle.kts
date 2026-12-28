plugins {
    id("kmp.multiplatform.library")
}

kotlin {
    android {
        namespace = "com.kmp.base.core.telemetry"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(project(":core:logger"))
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.kotest.property)
        }
    }
}

