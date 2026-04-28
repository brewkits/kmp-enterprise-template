plugins {
    id("kmp.multiplatform.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.atomicfu)
            implementation(libs.kotlinx.datetime)
        }
        commonTest.dependencies {
            // dependencies are now provided by the convention plugin
        }
    }
}

android {
    namespace = "com.kmp.base.core.logger"
    buildFeatures {
        buildConfig = true
    }
}
