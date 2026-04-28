package com.kmp.base.core.logger

import kotlinx.atomicfu.atomic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Clock

/**
 * Represents an application layer for logging purposes.
 *
 * This open class allows unlimited extensibility - users can define custom layers
 * for different architectures (Clean Architecture, multi-module, etc.) while maintaining
 * backward compatibility with built-in layers.
 *
 * Built-in layers:
 * - UI, VIEWMODEL, REPOSITORY, NETWORK, DATABASE (core layers)
 * - DOMAIN, USECASE, CACHE (extended layers)
 *
 * Usage:
 * ```kotlin
 * // Using built-in layers
 * FlowLogger.log(Layer.UI, LogType.INPUT, "Button clicked")
 *
 * // Define custom layers
 * object Analytics : Layer("ANALYTICS")
 * object AuthFeature : Layer("FEATURE_AUTH")
 * data class ModuleLayer(val moduleName: String) : Layer("MODULE_$moduleName")
 *
 * // Use custom layers
 * FlowLogger.log(Analytics, LogType.INFO, "Event tracked")
 * FlowLogger.log(AuthFeature, LogType.INPUT, "Login attempt")
 * ```
 */
open class Layer(val name: String) {
    // Core built-in layers (original)
    object UI : Layer("UI")

    object VIEWMODEL : Layer("VIEWMODEL")

    object REPOSITORY : Layer("REPOSITORY")

    object NETWORK : Layer("NETWORK")

    object DATABASE : Layer("DATABASE")

    // Extended built-in layers (new)
    object DOMAIN : Layer("DOMAIN")

    object USECASE : Layer("USECASE")

    object CACHE : Layer("CACHE")

    companion object {
        /**
         * Returns all built-in layers (core + extended).
         * Use this instead of the removed Layer.values() enum method.
         */
        fun builtInLayers(): List<Layer> =
            listOf(
                UI,
                VIEWMODEL,
                REPOSITORY,
                NETWORK,
                DATABASE,
                DOMAIN,
                USECASE,
                CACHE
            )

        /**
         * Returns only the original core layers.
         * Useful for backward compatibility or when you only need the core architecture layers.
         */
        fun coreLayers(): List<Layer> =
            listOf(
                UI,
                VIEWMODEL,
                REPOSITORY,
                NETWORK,
                DATABASE
            )

        /**
         * Finds a built-in layer by name (case-insensitive).
         * Use this instead of the removed Layer.valueOf() enum method.
         *
         * @param name The layer name to search for
         * @return The matching Layer, or null if not found
         */
        fun fromName(name: String): Layer? {
            return builtInLayers().find {
                it.name.equals(name, ignoreCase = true)
            }
        }
    }

    override fun toString(): String = name

    override fun equals(other: Any?): Boolean = this === other || (other is Layer && name == other.name)

    override fun hashCode(): Int = name.hashCode()
}

enum class LogType {
    INPUT,
    OUTPUT,
    TRANSFORM,
    ERROR,
    INFO
}

data class LogEntry(
    val id: Long,
    val layer: Layer,
    val type: LogType,
    val message: String,
    val data: String? = null,
    val timestamp: String
)

/**
 * Flow-based logger for tracking data flow through application layers.
 *
 * This logger maintains an in-memory list of log entries with automatic memory management.
 * Logs are bounded to [MAX_LOGS] entries to prevent memory leaks.
 *
 * Thread-safe: Uses atomic counter for ID generation.
 *
 * Performance: FlowLogger can be disabled in production builds to avoid overhead.
 * By default, it's enabled only in debug builds.
 *
 * Usage:
 * ```kotlin
 * // Enable/disable (typically in Application.onCreate)
 * FlowLogger.isEnabled = isDebug  // Default behavior
 * FlowLogger.isEnabled = true     // Always enabled
 * FlowLogger.isEnabled = false    // Always disabled
 *
 * // Log as normal
 * FlowLogger.uiInput("Button clicked")
 * ```
 */
object FlowLogger {
    /**
     * Maximum number of log entries to keep in memory.
     * When exceeded, oldest entries are automatically removed.
     */
    private const val MAX_LOGS = 500

    /**
     * Controls whether FlowLogger is active.
     *
     * When disabled, log() calls return immediately without creating objects,
     * preventing GC pressure in production builds.
     *
     * It is recommended to initialize this in Application.onCreate or main()
     * using values from BuildConfiguration.
     */
    var isEnabled: Boolean = false

    private val logCounter = atomic(0L)
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    /**
     * Clears all log entries and resets the counter.
     */
    fun clear() {
        logCounter.value = 0L
        _logs.value = emptyList()
    }

    /**
     * Logs an entry with the specified layer, type, message, and optional data.
     *
     * If [isEnabled] is false, this method returns immediately without creating objects,
     * preventing GC pressure in production builds.
     *
     * @param layer The application layer where the log originated
     * @param type The type of log entry
     * @param message The log message
     * @param data Optional additional data in string format
     */
    fun log(
        layer: Layer,
        type: LogType,
        message: String,
        data: String? = null
    ) {
        // Fast path: Return immediately if disabled (zero overhead in production)
        if (!isEnabled) return

        val entry = LogEntry(
            id = logCounter.incrementAndGet(),
            layer = layer,
            type = type,
            message = message,
            data = data,
            timestamp = Clock.System.now().toString()
        )
        // Keep only the last MAX_LOGS entries to prevent memory leak
        _logs.value = (_logs.value + entry).takeLast(MAX_LOGS)
    }

    // Convenience methods
    fun uiInput(
        message: String,
        data: String? = null
    ) {
        log(Layer.UI, LogType.INPUT, message, data)
    }

    fun uiOutput(
        message: String,
        data: String? = null
    ) {
        log(Layer.UI, LogType.OUTPUT, message, data)
    }

    fun viewModelInput(
        message: String,
        data: String? = null
    ) {
        log(Layer.VIEWMODEL, LogType.INPUT, message, data)
    }

    fun viewModelOutput(
        message: String,
        data: String? = null
    ) {
        log(Layer.VIEWMODEL, LogType.OUTPUT, message, data)
    }

    fun viewModelTransform(
        message: String,
        data: String? = null
    ) {
        log(Layer.VIEWMODEL, LogType.TRANSFORM, message, data)
    }

    fun repositoryInput(
        message: String,
        data: String? = null
    ) {
        log(Layer.REPOSITORY, LogType.INPUT, message, data)
    }

    fun repositoryOutput(
        message: String,
        data: String? = null
    ) {
        log(Layer.REPOSITORY, LogType.OUTPUT, message, data)
    }

    fun repositoryTransform(
        message: String,
        data: String? = null
    ) {
        log(Layer.REPOSITORY, LogType.TRANSFORM, message, data)
    }

    fun networkInput(
        message: String,
        data: String? = null
    ) {
        log(Layer.NETWORK, LogType.INPUT, message, data)
    }

    fun networkOutput(
        message: String,
        data: String? = null
    ) {
        log(Layer.NETWORK, LogType.OUTPUT, message, data)
    }

    fun databaseInput(
        message: String,
        data: String? = null
    ) {
        log(Layer.DATABASE, LogType.INPUT, message, data)
    }

    fun databaseOutput(
        message: String,
        data: String? = null
    ) {
        log(Layer.DATABASE, LogType.OUTPUT, message, data)
    }

    fun domainInput(
        message: String,
        data: String? = null
    ) {
        log(Layer.DOMAIN, LogType.INPUT, message, data)
    }

    fun domainOutput(
        message: String,
        data: String? = null
    ) {
        log(Layer.DOMAIN, LogType.OUTPUT, message, data)
    }

    fun domainTransform(
        message: String,
        data: String? = null
    ) {
        log(Layer.DOMAIN, LogType.TRANSFORM, message, data)
    }

    fun useCaseInput(
        message: String,
        data: String? = null
    ) {
        log(Layer.USECASE, LogType.INPUT, message, data)
    }

    fun useCaseOutput(
        message: String,
        data: String? = null
    ) {
        log(Layer.USECASE, LogType.OUTPUT, message, data)
    }

    fun useCaseTransform(
        message: String,
        data: String? = null
    ) {
        log(Layer.USECASE, LogType.TRANSFORM, message, data)
    }

    fun cacheInput(
        message: String,
        data: String? = null
    ) {
        log(Layer.CACHE, LogType.INPUT, message, data)
    }

    fun cacheOutput(
        message: String,
        data: String? = null
    ) {
        log(Layer.CACHE, LogType.OUTPUT, message, data)
    }

    fun error(
        layer: Layer,
        message: String,
        data: String? = null
    ) {
        log(layer, LogType.ERROR, message, data)
    }

    fun info(
        layer: Layer,
        message: String,
        data: String? = null
    ) {
        log(layer, LogType.INFO, message, data)
    }
}
