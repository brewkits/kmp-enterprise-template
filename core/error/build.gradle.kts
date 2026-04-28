plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Logging for error tracking
            implementation(project(":core:logger"))

            // Serialization for ApiError
            api(libs.kotlinx.serialization.json)

            // Ktor for exception mapping
            implementation(libs.ktor.client.core)
        }
        commonTest.dependencies {
            // dependencies are now provided by the convention plugin
        }
    }
}

android {
    namespace = "com.kmp.base.core.error"
}
