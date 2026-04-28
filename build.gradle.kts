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
    id("com.google.gms.google-services") version "4.4.2" apply false
    id("com.google.firebase.crashlytics") version "3.0.2" apply false
    id("com.google.firebase.appdistribution") version "5.0.0" apply false

    // Version update checker
    id("com.github.ben-manes.versions") version "0.51.0"
}

apply(plugin = "org.jetbrains.kotlinx.kover")
apply(plugin = "com.diffplug.spotless")

subprojects {
    if (path.startsWith(":core:") || path.startsWith(":feature:")) {
        apply(plugin = "org.jetbrains.kotlinx.kover")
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
        ktlint(libs.versions.ktlint.get())
        trimTrailingWhitespace()
        indentWithSpaces()
        endWithNewline()
    }
}
