plugins {
    id("kmp.multiplatform.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
            implementation(project(":core:storage"))
            implementation(libs.koin.core)
            implementation(libs.kotlinx.atomicfu)
        }
    }
}

android {
    namespace = "com.kmp.base.core.feature"
}
