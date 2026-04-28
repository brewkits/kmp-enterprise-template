package com.kmp.base.core.logger

/**
 * Interface for build-time configurations that vary by platform or build type.
 * Injecting this interface via Koin makes code more testable than using expect/actual.
 */
interface BuildConfiguration {
    /**
     * Returns true if the current build is a debug build.
     */
    val isDebug: Boolean

    /**
     * Returns the version name of the application.
     */
    val versionName: String

    /**
     * Returns the build number/code of the application.
     */
    val buildNumber: String
}

/**
 * A default implementation for common usage, still allowing for injection.
 */
class DefaultBuildConfiguration(
    override val isDebug: Boolean = false,
    override val versionName: String = "1.0.0",
    override val buildNumber: String = "1"
) : BuildConfiguration
