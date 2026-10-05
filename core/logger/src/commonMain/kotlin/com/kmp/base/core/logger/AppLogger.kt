package com.kmp.base.core.logger

import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.update

expect fun platformLog(
    level: AppLogLevel,
    tag: String,
    message: String,
    throwable: Throwable? = null
)

/**
 * Cross-platform logger with pluggable logging backends (Tree pattern).
 *
 * Inspired by Timber, AppLogger supports multiple logging implementations (trees)
 * that can be planted/uprooted at runtime. This allows different logging strategies
 * for different environments (Debug vs Release, Development vs Production).
 *
 * Basic Usage:
 * ```kotlin
 * // Setup (typically in Application.onCreate or main())
 * val buildConfig: BuildConfiguration = ... // get from Koin
 * if (buildConfig.isDebug) {
 *     AppLogger.plant(DebugTree(buildConfig))  // Console logging
 * }
 * AppLogger.plant(CrashlyticsTree())  // Error reporting (always active)
 * ```
 * // Use
 * AppLogger.d("TAG", "Debug message")
 * AppLogger.e("TAG", "Error", exception)
 * ```
 *
 * Advanced Usage:
 * ```kotlin
 * // Filter by level
 * AppLogger.plant(FilteredTree(AppLogLevel.WARNING, DebugTree()))
 *
 * // Filter by tag
 * AppLogger.plant(TagFilterTree(setOf("Network", "Database"), DebugTree()))
 * ```
 */
object AppLogger {
    private val _forest = atomic(emptyList<LogTree>())

    /**
     * Plants a logging tree. The tree will receive all subsequent log calls.
     *
     * Thread-safe: Uses atomic copy-on-write for lock-free updates.
     *
     * @param tree The logging tree to plant
     */
    fun plant(tree: LogTree) {
        _forest.update { it + tree }
    }

    /**
     * Removes a logging tree.
     *
     * Thread-safe: Uses atomic copy-on-write for lock-free updates.
     *
     * @param tree The logging tree to remove
     */
    fun uproot(tree: LogTree) {
        _forest.update { it - tree }
    }

    /**
     * Removes all logging trees.
     *
     * Thread-safe: Uses atomic assignment for lock-free updates.
     */
    fun uprootAll() {
        _forest.value = emptyList()
    }

    /**
     * Gets the number of planted trees (useful for testing).
     *
     * Thread-safe: Reads immutable snapshot.
     */
    fun treeCount(): Int = _forest.value.size

    /** True if a planted tree matches [predicate]; lets start-up code avoid planting duplicates. */
    fun isPlanted(predicate: (LogTree) -> Boolean): Boolean = _forest.value.any(predicate)

    private fun log(
        level: AppLogLevel,
        tag: String,
        message: String,
        throwable: Throwable? = null
    ) {
        // Thread-safe: Read immutable snapshot (never blocked by plant/uproot operations)
        val trees = _forest.value

        // Send to all planted trees
        trees.forEach { tree ->
            try {
                tree.log(level, tag, message, throwable)
            } catch (e: Exception) {
                // Fail-safe: Prevent one bad tree from crashing the app
                platformLog(AppLogLevel.ERROR, "AppLogger", "Tree ${tree::class.simpleName} failed to log", e)
            }
        }
    }

    /**
     * Log an error message with optional exception.
     */
    fun e(
        tag: String,
        message: String,
        throwable: Throwable? = null
    ) {
        log(AppLogLevel.ERROR, tag, message, throwable)
    }

    /**
     * Log a warning message with optional exception.
     */
    fun w(
        tag: String,
        message: String,
        throwable: Throwable? = null
    ) {
        log(AppLogLevel.WARNING, tag, message, throwable)
    }

    /**
     * Log a debug message.
     */
    fun d(
        tag: String,
        message: String
    ) {
        log(AppLogLevel.DEBUG, tag, message)
    }

    /**
     * Log an informational message.
     */
    fun i(
        tag: String,
        message: String
    ) {
        log(AppLogLevel.INFO, tag, message)
    }
}
