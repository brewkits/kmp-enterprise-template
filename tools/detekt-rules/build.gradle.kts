plugins {
    // No version — Kotlin JVM plugin is already on the classpath via build-logic pluginManagement.
    // Specifying a version here causes "already on classpath with unknown version" conflict.
    kotlin("jvm")
}

group = "com.kmp.base.tools"

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

dependencies {
    compileOnly(libs.detekt.api)
    testImplementation(libs.detekt.test)
    testImplementation(kotlin("test"))
}
