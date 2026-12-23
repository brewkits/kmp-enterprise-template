plugins {
    id("kmp.multiplatform.api")
}

kotlin {
    android {
        namespace = "com.kmp.base.mini_app.booking.api"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:miniapp-api"))
        }
    }
}
