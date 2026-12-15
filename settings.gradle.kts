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

// AGP is pinned to 8.x: AGP 9 breaks the KMP module structure. Android Studio's AGP Upgrade
// Assistant rewrites it in one click, so fail here, before plugins resolve, with a readable reason.
val pinnedAgpVersion =
    Regex("""(?m)^agp\s*=\s*"([^"]+)"""")
        .find(file("gradle/libs.versions.toml").readText())
        ?.groupValues
        ?.get(1)
require(pinnedAgpVersion?.startsWith("8.") == true) {
    "AGP must stay on 8.x, but gradle/libs.versions.toml says '$pinnedAgpVersion'. " +
        "Revert gradle.properties, gradle/libs.versions.toml and gradle-wrapper.properties (see CLAUDE.md)."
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
