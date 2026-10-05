rootProject.name = "kmp_base"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

include(":composeApp")
include(":core:logger")
include(":core:network")
include(":core:storage")
include(":core:database")
include(":core:error")
include(":core:common")
include(":core:navigation")
include(":core:ui")
include(":core:feature-toggles")
include(":core:notifications")
include(":core:telemetry")
include(":core:miniapp-api")
include(":core:miniapp-runtime")

include(":feature:login:api")
include(":feature:login:impl")
include(":feature:user:api")
include(":feature:user:impl")
include(":feature:settings:api")
include(":feature:settings:impl")
include(":feature:market:api")
include(":feature:market:impl")
include(":feature:portfolio:api")
include(":feature:portfolio:impl")
include(":feature:auth-otp:api")
include(":feature:auth-otp:impl")
include(":feature:onboarding:api")
include(":feature:onboarding:impl")
include(":feature:di-aggregator")
include(":feature:synergy-demo:api")
include(":feature:synergy-demo:impl")

include(":mini_apps:booking:api")
include(":mini_apps:booking:impl")

include(":tools:detekt-rules")
include(":benchmark")
