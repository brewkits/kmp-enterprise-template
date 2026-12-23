plugins {
    id("kmp.multiplatform.library")
}

kotlin {
    android {
        namespace = "com.kmp.base.core.notifications"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(project(":core:logger"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            // PushTokenProvider was a stub returning null because this dependency was missing —
            // the real FCM calls sat commented out in the source. Version aligned with the BOM
            // already used by :composeApp.
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.messaging)
        }
        androidHostTest.dependencies {
            implementation(libs.robolectric)
            implementation(libs.androidx.test.core)
            implementation(libs.androidx.test.junit)
        }
    }
}
