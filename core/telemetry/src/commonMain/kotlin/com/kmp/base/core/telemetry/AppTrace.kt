package com.kmp.base.core.telemetry

import com.kmp.base.core.logger.AppLogger
import kotlinx.datetime.Clock

/**
 * Lightweight distributed tracing interface.
 *
 * Each [AppTrace] represents a logical operation (a "span") with:
 * - A unique [traceId] propagated through the entire call chain (UI → ViewModel → Network)
 * - Attributes (key-value metadata) added at any layer
 * - Events (named timestamps) marking significant sub-steps
 *
 * All spans from a single user action share the same [traceId], so logs from
 * UI, ViewModel, Repository, and Network can be correlated in any log aggregator.
 *
 * Backend integration: inject traceId into HTTP requests via `X-Trace-ID` header.
 * Server logs the same ID → full end-to-end trace reconstruction.
 *
 * Usage:
 * ```kotlin
 * val trace = AppTracer.start("login_flow")
 * try {
 *     trace.addEvent("validation_passed")
 *     val result = repository.login(request)
 *     trace.setAttribute("result", "success")
 * } finally {
 *     trace.end()
 * }
 * ```
 */
public interface AppTrace {
    public val traceId: String
    public val spanName: String

    public fun setAttribute(
        key: String,
        value: String
    )

    public fun addEvent(name: String)

    public fun end()
}

/**
 * No-op implementation — used in tests and when telemetry backend is not configured.
 * Zero allocation cost; all methods are empty.
 */
public object NoOpTrace : AppTrace {
    public override val traceId: String = "noop"
    public override val spanName: String = "noop"

    public override fun setAttribute(
        key: String,
        value: String
    ) = Unit

    public override fun addEvent(name: String) = Unit

    public override fun end() = Unit
}

/**
 * Logging-backed trace — writes span lifecycle to [AppLogger].
 * Use in DEV/STAGING to see traces in Logcat without a backend.
 */
public class LoggingTrace(
    public override val traceId: String,
    public override val spanName: String,
) : AppTrace {
    private val startMs = Clock.System.now().toEpochMilliseconds()
    private val attributes = mutableMapOf<String, String>()
    private val events = mutableListOf<String>()

    public override fun setAttribute(
        key: String,
        value: String
    ) {
        attributes[key] = value
    }

    public override fun addEvent(name: String) {
        val offsetMs = Clock.System.now().toEpochMilliseconds() - startMs
        events += "$name@${offsetMs}ms"
    }

    public override fun end() {
        val durationMs = Clock.System.now().toEpochMilliseconds() - startMs
        AppLogger.d(
            "TRACE",
            "[$traceId] $spanName completed in ${durationMs}ms | " +
                "events=$events | attrs=$attributes"
        )
    }
}
