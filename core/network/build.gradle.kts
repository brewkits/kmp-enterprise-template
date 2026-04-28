plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Project dependencies
            implementation(project(":core:logger"))
            api(project(":core:error"))

            // Ktor 3.x
            api(libs.ktor.client.core)
            api(libs.ktor.client.auth)
            api(libs.ktor.client.content.negotiation)
            api(libs.ktor.serialization.json)
            api(libs.ktor.client.logging)
            api(libs.ktor.client.mock)
            api(libs.ktor.client.websockets)

            // Serialization & Utils
            api(libs.kotlinx.serialization.json)
            api(libs.kotlinx.datetime)
            
            // Research: Cryptography for SSL Pinning
            api(libs.cryptography.core)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.cryptography.provider.jdk)
            implementation(libs.certificatetransparency.android)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.cryptography.provider.apple)
        }
        commonTest.dependencies {
            // dependencies are now provided by the convention plugin
        }
    }
}

android {
    namespace = "com.kmp.base.core.network"
}
