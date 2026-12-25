plugins {
    id("kmp.multiplatform.library")
}

kotlin {
    android {
        namespace = "com.kmp.base.feature.di"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":feature:wallet:impl"))
            implementation(project(":feature:store:impl"))
            implementation(project(":mini_apps:splitbill:impl"))
            api(project(":core:common"))
            api(project(":core:navigation"))

            // 🚀 AGGREGATION POINT: di-aggregator is the ONLY place that depends on :impl
            // Any change here will NOT trigger a full recompilation of composeApp logic.
            implementation(project(":feature:user:impl"))
            implementation(project(":feature:login:impl"))
            implementation(project(":feature:settings:impl"))
            implementation(project(":feature:market:impl"))
            implementation(project(":feature:portfolio:impl"))
            implementation(project(":feature:auth-otp:impl"))
            implementation(project(":feature:onboarding:impl"))
            implementation(project(":feature:showcase:impl"))
            implementation(project(":feature:synergy-demo:impl"))

            // 🚀 MINI-APP ECOSYSTEM
            implementation(project(":core:miniapp-api"))
            implementation(project(":core:miniapp-runtime"))
            implementation(project(":mini_apps:booking:impl"))

            implementation(libs.koin.core)
        }
    }
}

