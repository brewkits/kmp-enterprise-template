package com.kmp.base.core.common.analytics

/**
 * Bridge interface for analytics.
 * Modules depend on this interface, not concrete implementations.
 */
public interface AnalyticsBridge {
    public fun logEvent(
        name: String,
        params: Map<String, Any> = emptyMap()
    )

    public fun logError(
        message: String,
        throwable: Throwable? = null
    )
}

/**
 * Default implementation for when no analytics is enabled or in test environments.
 */
public class NoOpAnalyticsBridge : AnalyticsBridge {
    public override fun logEvent(
        name: String,
        params: Map<String, Any>
    ) = Unit

    public override fun logError(
        message: String,
        throwable: Throwable?
    ) = Unit
}
