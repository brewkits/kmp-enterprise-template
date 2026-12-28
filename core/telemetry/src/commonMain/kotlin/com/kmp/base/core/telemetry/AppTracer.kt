package com.kmp.base.core.telemetry

import kotlin.random.Random

/**
 * Entry point for creating [AppTrace] spans.
 *
 * The active [TraceBackend] is injectable — swap between [NoOpTraceBackend] (production/test)
 * and [LoggingTraceBackend] (debug) via DI without changing call sites.
 *
 * Usage:
 * ```kotlin
 * // In DI module:
 * single<TraceBackend> { LoggingTraceBackend() }
 *
 * // At call site:
 * val trace = AppTracer.start("market_fetch")
 * ```
 */
public object AppTracer {
    private var backend: TraceBackend = NoOpTraceBackend()

    public fun configure(backend: TraceBackend) {
        this.backend = backend
    }

    /** Starts a new root span with a freshly generated [traceId]. */
    public fun start(spanName: String): AppTrace =
        backend.startSpan(
            traceId = generateTraceId(),
            spanName = spanName,
        )

    /** Starts a child span that inherits [parentTraceId] from the parent. */
    public fun child(
        parentTraceId: String,
        spanName: String
    ): AppTrace =
        backend.startSpan(
            traceId = parentTraceId,
            spanName = spanName,
        )

    private const val TRACE_ID_BYTES = 8

    private fun generateTraceId(): String {
        val bytes = Random.nextBytes(TRACE_ID_BYTES)
        return bytes.toHexString()
    }
}

public interface TraceBackend {
    public fun startSpan(
        traceId: String,
        spanName: String
    ): AppTrace
}

public class NoOpTraceBackend : TraceBackend {
    public override fun startSpan(
        traceId: String,
        spanName: String
    ): AppTrace = NoOpTrace
}

public class LoggingTraceBackend : TraceBackend {
    public override fun startSpan(
        traceId: String,
        spanName: String
    ): AppTrace = LoggingTrace(traceId, spanName)
}
