plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.skie) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.kover)
    alias(libs.plugins.spotless) apply false
    alias(libs.plugins.detekt)
    alias(libs.plugins.dependencyGuard) apply false

    // 🛡️ Firebase Infrastructure
    id("com.google.gms.google-services") version "4.5.0" apply false
    id("com.google.firebase.crashlytics") version "3.0.8" apply false
    id("com.google.firebase.appdistribution") version "5.3.0" apply false

    // Version update checker
    id("com.github.ben-manes.versions") version "0.64.0"
}

apply(plugin = "org.jetbrains.kotlinx.kover")
apply(plugin = "com.diffplug.spotless")

subprojects {
    if (path.startsWith(":core:") || path.startsWith(":feature:")) {
        apply(plugin = "org.jetbrains.kotlinx.kover")
    }

    // ktor-client-okhttp:3.6.0 pulls okhttp 5.5.0, whose AAR raised minCompileSdk to 37 — above
    // what this project's still-AGP-8.x module structure supports (max compileSdk 36 on 8.13.2).
    // Cap at the last okhttp release built against compileSdk 36 until the AGP 9 / Android-KMP
    // library plugin migration happens (see MultiplatformLibraryConventionPlugin.kt).
    configurations.all {
        resolutionStrategy.force("com.squareup.okhttp3:okhttp:5.4.0")
    }
}

dependencies {
    kover(project(":core:common"))
    kover(project(":core:database"))
    kover(project(":core:error"))
    kover(project(":core:feature-toggles"))
    kover(project(":core:logger"))
    kover(project(":core:navigation"))
    kover(project(":core:network"))
    kover(project(":core:notifications"))
    kover(project(":core:storage"))
    kover(project(":core:ui"))
    kover(project(":core:telemetry"))
    kover(project(":feature:login:api"))
    kover(project(":feature:login:impl"))
    kover(project(":feature:market:api"))
    kover(project(":feature:market:impl"))
    kover(project(":feature:portfolio:api"))
    kover(project(":feature:portfolio:impl"))
    kover(project(":feature:settings:api"))
    kover(project(":feature:settings:impl"))
}

// Detekt — static analysis with custom MVI rules
configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
    config.setFrom("$rootDir/config/detekt.yml")
    buildUponDefaultConfig = true
    parallel = true
    source.setFrom(
        "composeApp/src",
        "core/*/src/commonMain",
        "feature/*/impl/src/commonMain",
        "feature/*/api/src/commonMain"
    )
}

dependencies {
    "detektPlugins"(project(":tools:detekt-rules"))
}

configure<com.diffplug.gradle.spotless.SpotlessExtension> {
    kotlin {
        target("**/*.kt")
        // Mustache scaffold templates (make_feature.sh) — package/class names contain
        // {{ }} placeholders and are never compiled as-is, so ktlint can't parse them.
        targetExclude("tools/bricks/**")
        ktlint(libs.versions.ktlint.get())
        trimTrailingWhitespace()
        indentWithSpaces()
        endWithNewline()
    }
}
