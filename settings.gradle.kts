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

// Library modules use AGP 9's com.android.kotlin.multiplatform.library plugin (through the
// kmp.multiplatform.library convention) and the app lives in :androidApp. AGP 8 cannot build
// that layout, so fail here, before plugins resolve, with a readable reason.
val agpVersion =
    Regex("""(?m)^agp\s*=\s*"([^"]+)"""")
        .find(file("gradle/libs.versions.toml").readText())
        ?.groupValues
        ?.get(1)
require(agpVersion?.substringBefore('.')?.toIntOrNull()?.let { it >= 9 } == true) {
    "This build needs AGP 9 or later, but gradle/libs.versions.toml says '$agpVersion'."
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

include(":androidApp")
include(":composeApp")
include(":core:logger")
include(":core:network")
include(":core:storage")
include(":core:database")
include(":core:error")
include(":core:common")
include(":core:navigation")
include(":core:ui")
include(":core:ui-testing")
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
include(":feature:wallet:api")
include(":feature:wallet:impl")
include(":feature:store:api")
include(":feature:store:impl")

include(":feature:di-aggregator")
include(":feature:showcase:api")
include(":feature:showcase:impl")
include(":feature:synergy-demo:api")
include(":feature:synergy-demo:impl")

include(":mini_apps:booking:api")
include(":mini_apps:booking:impl")
include(":mini_apps:splitbill:impl")

include(":tools:detekt-rules")
include(":benchmark")
