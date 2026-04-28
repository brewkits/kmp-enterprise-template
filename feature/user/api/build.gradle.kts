plugins {
    id("kmp.multiplatform.api")
    alias(libs.plugins.kotlinSerialization)
}

android {
    namespace = "com.kmp.base.feature.user.api"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
            implementation(project(":core:storage"))
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }
    }
}
