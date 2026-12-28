plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    android {
        namespace = "com.kmp.base.feature.showcase.impl"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":feature:showcase:api"))
            implementation(project(":core:common"))
            implementation(project(":core:error"))
            implementation(project(":core:network"))
            implementation(project(":core:ui"))
            implementation(project(":core:miniapp-api"))

            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.materialIcons)

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.kotlinx.serialization.json)
        }
        val androidHostTest by getting {
            dependencies {
                implementation(project(":core:ui-testing"))
                implementation(libs.mockk)
            }
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
        }
    }
}
