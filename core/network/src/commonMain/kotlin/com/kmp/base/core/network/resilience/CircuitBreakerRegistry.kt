package com.kmp.base.core.network.resilience

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Global registry for [CircuitBreaker] instances, keyed by **host** (e.g. "api.brewkits.dev").
 *
 * ## Why host-scoped, not DataSource-scoped?
 *
 * If each [BaseRemoteDataSource] owns its own [CircuitBreaker], and 10 DataSources all talk to
 * the same backend host, then each DataSource needs to independently fail `failureThreshold` times
 * before its own breaker opens. During a server outage, the backend receives 10× the hammering
 * instead of being protected by a single shared breaker.
 *
 * By sharing one [CircuitBreaker] per **host**, the first DataSource to hit the threshold opens
 * the circuit for ALL DataSources targeting that host simultaneously.
 *
 * ## Usage in Koin DI:
 * ```kotlin
 * // In AppModule / NetworkModule:
 * single { CircuitBreakerRegistry() }
 *
 * // In each DataSource factory:
 * single {
 *     MyRemoteDataSource(
 *         networkClient = get(),
 *         errorNormalizer = get(),
 *         circuitBreaker = get<CircuitBreakerRegistry>()
 *             .getOrCreate("api.brewkits.dev")
 *     )
 * }
 * ```
 *
 * [CircuitBreaker] instances are created lazily on first access and cached for the lifetime of the
 * registry (which should be singleton-scoped in Koin).
 */
class CircuitBreakerRegistry(
    private val defaultFailureThreshold: Int = 5,
    private val defaultResetTimeoutMs: Long = 60_000L,
) {
    private val mutex = Mutex()
    private val breakers = mutableMapOf<String, CircuitBreaker>()

    /**
     * Returns the [CircuitBreaker] for [host], creating one with default config if absent.
     *
     * Thread-safe — uses a [Mutex] to prevent duplicate creation under concurrent access.
     *
     * @param host The base hostname (e.g. "api.brewkits.dev"). Should NOT include protocol or path.
     * @param failureThreshold Override the default failure threshold for this specific host.
     * @param resetTimeoutMs Override the default reset timeout for this specific host.
     */
    suspend fun getOrCreate(
        host: String,
        failureThreshold: Int = defaultFailureThreshold,
        resetTimeoutMs: Long = defaultResetTimeoutMs,
    ): CircuitBreaker =
        mutex.withLock {
            breakers.getOrPut(host) {
                CircuitBreaker(
                    name = host,
                    failureThreshold = failureThreshold,
                    resetTimeoutMs = resetTimeoutMs,
                )
            }
        }

    /**
     * Manually resets the circuit for [host] (e.g. after a network recovery notification).
     * No-op if no breaker exists for that host.
     */
    suspend fun reset(host: String) {
        mutex.withLock { breakers[host] }?.reset()
    }

    /** Returns all currently registered host names (for debugging / monitoring). */
    suspend fun registeredHosts(): Set<String> = mutex.withLock { breakers.keys.toSet() }
}
