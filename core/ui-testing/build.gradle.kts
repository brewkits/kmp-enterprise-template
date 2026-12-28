// Accessibility checks shared by the features' screen tests. Test code: nothing here ships.
plugins {
    id("kmp.multiplatform.library")
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    android {
        namespace = "com.kmp.base.core.ui.testing"
    }

    sourceSets {
        androidMain.dependencies {
            api(project(":core:ui"))
            api(libs.robolectric)
            api(libs.androidx.test.junit)
            api(libs.androidx.compose.ui.test.junit4)
            api(libs.androidx.compose.ui.test.manifest)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
        }
    }
}
