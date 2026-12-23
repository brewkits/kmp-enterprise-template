plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    android {
        namespace = "com.kmp.base.mini_app.booking.impl"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":mini_apps:booking:api"))
            implementation(project(":core:miniapp-api"))
            implementation(project(":core:ui"))
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
        }
    }
}
