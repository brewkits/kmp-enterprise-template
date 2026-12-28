package com.kmp.base.core.network

import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.logger.catching
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.core.network.resilience.CircuitOpenException
import com.kmp.base.core.network.transformer.ResponseTransformer
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.util.reflect.TypeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

/** What is being called, and how its body becomes a value. */
internal class ApiCall(
    val method: String,
    val path: String,
    val type: TypeInfo,
    val transformer: ResponseTransformer,
)

/** Turns an HTTP call into a [NetworkResult]: every failure but cancellation becomes an error. */
internal class ApiCallRunner(
    private val logTiming: Boolean,
    private val errorNormalizer: ErrorNormalizer,
    private val circuitBreaker: CircuitBreaker?,
) {
    suspend fun <T> run(
        call: ApiCall,
        send: suspend () -> HttpResponse,
    ): NetworkResult<T> {
        if (circuitBreaker?.currentState() == CircuitBreaker.State.OPEN) return refused(call, circuitBreaker.name)
        val started = TimeSource.Monotonic.markNow()
        return catching { read<T>(call, guarded(send).also { logTime(call, it, started) }) }.getOrElse {
            // Going offline is not a bug: a warning, not an error.
            if (it is NoConnectivityException) {
                AppLogger.w("NetworkClient", "[${call.method}] ${call.path} skipped — device is offline")
            } else {
                val ms = started.elapsedNow().inWholeMilliseconds
                AppLogger.e("Performance", "[${call.method}] ${call.path} FAILED after ${ms}ms", it)
            }
            failure(exception = it)
        }
    }

    private fun refused(
        call: ApiCall,
        circuit: String,
    ): NetworkResult.Error {
        val rejection = CircuitOpenException("Circuit [$circuit] is OPEN — ${call.method} ${call.path} rejected")
        return failure(HttpStatusCode.ServiceUnavailable.value, exception = rejection)
    }

    /** Ktor returns a 5xx as an ordinary response, so it has to be named as a failure. */
    private suspend fun guarded(send: suspend () -> HttpResponse): HttpResponse =
        circuitBreaker?.execute(
            isFailure = { it.status.value >= HttpStatusCode.InternalServerError.value },
            block = send,
        ) ?: send()

    private suspend fun <T> read(
        call: ApiCall,
        response: HttpResponse,
    ): NetworkResult<T> {
        val status = response.status.value
        val result = catching {
            withContext(Dispatchers.Default) { call.transformer.transform<T>(response, call.type) }
        }.getOrElse { return failure(status, exception = it) }
        return if (result is NetworkResult.Error) failure(result.code, result.apiError, result.exception) else result
    }

    private fun failure(
        status: Int? = null,
        apiError: ApiError? = null,
        exception: Throwable? = null,
    ): NetworkResult.Error {
        val normalized = errorNormalizer.normalize(status, apiError, exception)
        return NetworkResult.Error(normalized.messageKey, status, exception as? Exception, normalized)
    }

    private fun logTime(
        call: ApiCall,
        response: HttpResponse,
        started: TimeSource.Monotonic.ValueTimeMark,
    ) {
        if (!logTiming) return
        val ms = started.elapsedNow().inWholeMilliseconds
        AppLogger.d("Performance", "[${call.method}] ${call.path} took ${ms}ms | Status: ${response.status.value}")
    }
}
