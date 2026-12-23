plugins {
    id("kmp.multiplatform.library")
}

kotlin {
    android {
        namespace = "com.kmp.base.core.feature"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
            implementation(project(":core:storage"))
            implementation(libs.koin.core)
            implementation(libs.kotlinx.atomicfu)
        }
    }
}

