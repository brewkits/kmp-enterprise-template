plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    android {
        namespace = "com.kmp.base.core.miniapp.runtime"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:miniapp-api"))
            implementation(project(":core:common"))
            implementation(project(":core:ui"))
            implementation(project(":core:navigation"))
            implementation(project(":core:network"))
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)

            implementation(libs.cryptography.core)
        }
        androidMain.dependencies {
            implementation(libs.cryptography.provider.jdk)
        }
        iosMain.dependencies {
            implementation(libs.cryptography.provider.apple)
        }
    }
}
