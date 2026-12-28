plugins {
    id("kmp.multiplatform.api")
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    android {
        namespace = "com.kmp.base.feature.user.api"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
            implementation(project(":core:storage"))
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }
    }
}
