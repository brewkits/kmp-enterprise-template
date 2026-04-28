plugins {
    id("kmp.multiplatform.api")
}

android {
    namespace = "com.kmp.base.mini_app.booking.api"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:miniapp-api"))
        }
    }
}
