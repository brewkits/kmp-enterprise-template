package com.kmp.base.core.network

import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.logger.catching
import com.kmp.base.core.network.model.RefreshTokenRequest
import com.kmp.base.core.network.model.RefreshTokenResponse
import com.kmp.base.core.network.model.parseRefreshResponse
import io.ktor.client.HttpClient
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Renews the session after a 401, or ends it when the backend refuses to. [tokenClient] has no
 * Auth plugin, so a 401 from the refresh endpoint itself cannot start another refresh.
 */
internal class SessionRefresher(
    private val environment: Environment,
    private val tokenProvider: TokenProvider,
    private val tokenClient: HttpClient,
) {
    /**
     * RACE CONDITION GUARD: prevents multiple parallel 401 responses from each
     * triggering their own logout flow. Only the first caller that wins
     * the [logoutMutex] fires the logout — all others are silently ignored.
     *
     * Uses a simple Mutex + Boolean instead of AtomicBoolean because atomicfu is
     * not a dependency of :core:network. Reset to false when a new valid access
     * token is written via [TokenProvider.updateAccessToken].
     */
    private val logoutMutex = Mutex()
    private var isLoggingOut = false

    suspend fun reset() = logoutMutex.withLock { isLoggingOut = false }

    /**
     * New tokens, or null when the session is over. Throws [TokenRefreshTransientException] when
     * the backend could not be asked: the session is still valid then, so the UI must show
     * "retry" rather than kick the user back to the login screen.
     */
    suspend fun refresh(): BearerTokens? {
        val refreshToken = tokenProvider.getRefreshToken().orEmpty()
        if (refreshToken.isEmpty()) return null
        return catching { exchange(refreshToken) }.getOrElse {
            if (it is TokenRefreshTransientException) throw it
            AppLogger.e("NetworkClient", "Token refresh failed with network/timeout exception", it)
            throw TokenRefreshTransientException(HttpStatusCode.ServiceUnavailable.value)
        }
    }

    private suspend fun exchange(refreshToken: String): BearerTokens? {
        val url = environment.baseUrl.trimEnd('/') + "/" + environment.refreshTokenPath.trimStart('/')
        val response = tokenClient.post(url) {
            setBody(RefreshTokenRequest(refreshToken = refreshToken))
            contentType(ContentType.Application.Json)
        }
        val status = response.status
        if (status.isTransient()) {
            AppLogger.w("NetworkClient", "Transient error during refresh ($status) — keeping the session")
            throw TokenRefreshTransientException(status.value)
        }
        // 401 and 403: the token expired or was revoked. Any other client error (400, 404, 422, ...):
        // the refresh request itself is wrong, and retrying cannot fix it. A 404 from a
        // misconfigured refresh path used to be reported as transient: "retry", forever.
        return if (status.value in CLIENT_ERRORS) {
            AppLogger.e("NetworkClient", "Refresh refused with $status — ending the session")
            endRejectedSession(refreshToken)
            null
        } else {
            keep(refreshToken, parseRefreshResponse(response.bodyAsText()))
        }
    }

    /**
     * Honours refresh-token rotation: a rotated token must be kept, or the next refresh presents
     * a revoked one, takes a 401 and logs the user out. A backend that does not rotate sends none.
     *
     * A storage failure is only logged: the provider caches both tokens in memory before
     * persisting, so the session keeps working. Throwing would report a successful refresh as
     * transient and drop the rotated token — the next refresh would then end the session.
     */
    private suspend fun keep(
        used: String,
        renewed: RefreshTokenResponse,
    ): BearerTokens? {
        if (!persistRefreshedTokens(used, renewed.accessToken, renewed.refreshToken)) {
            AppLogger.w("NetworkClient", "Session ended during the refresh; discarding its tokens")
            return null
        }
        reset()
        return BearerTokens(renewed.accessToken, renewed.refreshToken ?: used)
    }

    /** False when the session [usedRefreshToken] belongs to is over: nothing was stored. */
    private suspend fun persistRefreshedTokens(
        usedRefreshToken: String,
        accessToken: String,
        rotatedRefreshToken: String?
    ): Boolean =
        catching { tokenProvider.replaceTokens(usedRefreshToken, accessToken, rotatedRefreshToken) }.getOrElse {
            AppLogger.e("NetworkClient", "Could not persist refreshed tokens; keeping them in memory", it)
            true
        }

    /**
     * The backend refused to renew the session [usedRefreshToken] belongs to. Ends that session
     * once, however many calls failed with it, and never a newer one.
     */
    private suspend fun endRejectedSession(usedRefreshToken: String) {
        val shouldLogout = logoutMutex.withLock {
            if (isLoggingOut) {
                false
            } else {
                isLoggingOut = tokenProvider.clearTokensIfCurrent(usedRefreshToken)
                isLoggingOut
            }
        }
        if (shouldLogout) {
            tokenProvider.notifyUnauthenticated()
        } else {
            AppLogger.w("NetworkClient", "Session already ended or replaced; no second logout")
        }
    }
}
