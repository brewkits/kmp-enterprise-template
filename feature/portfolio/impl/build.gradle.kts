plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    android {
        namespace = "com.kmp.base.feature.portfolio.impl"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":feature:portfolio:api"))
            implementation(project(":feature:user:api"))
            implementation(project(":feature:market:api"))
            implementation(project(":core:common"))
            implementation(project(":core:error"))
            implementation(project(":core:network"))
            implementation(project(":core:ui"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.components.resources)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.kotlinx.collections.immutable)
            implementation(libs.kotlinx.serialization.json)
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
            implementation(libs.ktor.client.mock)
        }
    }
}

