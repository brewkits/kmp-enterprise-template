plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    android {
        namespace = "com.kmp.base.feature.store.impl"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":feature:store:api"))
            implementation(project(":core:common"))
            implementation(project(":core:ui"))
            implementation(project(":core:miniapp-api"))
            implementation(project(":core:miniapp-runtime"))
            implementation(project(":core:network"))
            implementation(project(":core:logger"))

            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.materialIcons)
            implementation(libs.compose.components.resources)

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
        }
        val androidHostTest by getting {
            dependencies {
                implementation(libs.robolectric)
                implementation(libs.androidx.test.junit)
                implementation(libs.androidx.compose.ui.test.junit4)
                implementation(libs.androidx.compose.ui.test.manifest)
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
