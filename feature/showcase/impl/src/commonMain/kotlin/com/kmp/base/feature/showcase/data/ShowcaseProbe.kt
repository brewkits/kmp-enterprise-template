package com.kmp.base.feature.showcase.data

import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.NoConnectivityException
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.core.network.resilience.CircuitOpenException
import kotlinx.serialization.Serializable
import kotlin.time.TimeSource

@Serializable
internal data class PingResponse(
    val status: String,
)

/** How a probe call ended, as the production client reported it. */
enum class ProbeOutcome {
    SUCCESS,

    /** The connectivity plugin refused the call before any network work. */
    OFFLINE,

    /** The server kept failing after the client's retries. */
    SERVER_ERROR,

    /** The circuit breaker rejected the call without touching the network. */
    CIRCUIT_OPEN,
    OTHER_ERROR,
}

data class ProbeResult(
    val outcome: ProbeOutcome,
    val durationMs: Long,
    val httpStatus: Int? = null,
)

/**
 * A real call through the app's [NetworkClient] (token, trace id, retries, signing,
 * inspector) and a real [CircuitBreaker], so the chaos panel shows what production code does
 * with each injected fault.
 */
class ShowcaseProbe(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
    breaker: CircuitBreaker = CircuitBreaker(
        name = "showcase",
        failureThreshold = BREAKER_THRESHOLD,
        resetTimeoutMs = BREAKER_RESET_MS,
    ),
) : BaseRemoteDataSource(networkClient, errorNormalizer, circuitBreaker = breaker) {
    suspend fun ping(): ProbeResult {
        val mark = TimeSource.Monotonic.markNow()
        val result = get<PingResponse>(MockNetworkEngine.PING_PATH)
        val elapsed = mark.elapsedNow().inWholeMilliseconds
        return when (result) {
            is NetworkResult.Success -> ProbeResult(ProbeOutcome.SUCCESS, elapsed, httpStatus = OK)
            is NetworkResult.Error -> ProbeResult(classify(result), elapsed, httpStatus = result.code)
        }
    }

    suspend fun breakerState(): CircuitBreaker.State = requireNotNull(circuitBreaker).currentState()

    suspend fun resetBreaker() = requireNotNull(circuitBreaker).reset()

    private fun classify(error: NetworkResult.Error): ProbeOutcome =
        when {
            error.exception is NoConnectivityException -> ProbeOutcome.OFFLINE
            error.exception is CircuitOpenException -> ProbeOutcome.CIRCUIT_OPEN
            (error.code ?: 0) >= SERVER_ERROR -> ProbeOutcome.SERVER_ERROR
            else -> ProbeOutcome.OTHER_ERROR
        }

    companion object {
        const val BREAKER_THRESHOLD: Int = 3
        const val BREAKER_RESET_MS: Long = 15_000L
        private const val OK = 200
        private const val SERVER_ERROR = 500
    }
}
