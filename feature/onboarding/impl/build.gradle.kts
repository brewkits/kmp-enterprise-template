plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    android {
        namespace = "com.kmp.base.feature.onboarding.impl"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":feature:onboarding:api"))
            implementation(project(":core:common"))
            implementation(project(":core:ui"))
            implementation(project(":core:storage"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.animation)
            implementation(libs.koin.core)
            implementation(libs.koin.compose.viewmodel)
        }
        val androidHostTest by getting {
            dependencies {
                implementation(project(":core:ui-testing"))
                implementation(libs.mockk)
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

