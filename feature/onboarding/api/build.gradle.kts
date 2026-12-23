plugins {
    id("kmp.multiplatform.library")
}

kotlin {
    android {
        namespace = "com.kmp.base.feature.onboarding.api"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}

