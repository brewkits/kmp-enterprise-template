package com.kmp.base.feature.login.data.remote

import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.feature.user.api.local.getUserAccessToken
import com.kmp.base.feature.user.api.local.getUserRefreshToken
import com.kmp.base.feature.user.api.local.removeUserAccessToken
import com.kmp.base.feature.user.api.local.removeUserRefreshToken
import com.kmp.base.feature.user.api.local.setUserAccessToken
import com.kmp.base.feature.user.api.local.setUserRefreshToken
import com.kmp.base.core.common.mvi.GlobalMviEvents
import com.kmp.base.core.common.mvi.GlobalMviEvent
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Implementation of [TokenProvider] that bridges between Network and LocalStorage.
 *
 * ## In-memory cache
 * Tokens are cached after the first read to avoid repeated SecureStorage I/O
 * (EncryptedSharedPreferences / Keychain — typically 5–20ms per call). At startup,
 * without this cache, 10+ parallel API calls would each hit encrypted storage, creating
 * a bottleneck on Ktor's internal thread pool.
 *
 * Write-through: every write goes to both the in-memory cache and SecureStorage so the
 * cache never drifts from the persisted state. Clear wipes both atomically.
 *
 * ## Token Refresh Race Condition
 * **Ktor's built-in protection:** Ktor `bearer { refreshTokens {} }` holds an internal
 * `Mutex` that serializes concurrent refresh calls. If 5 requests get a 401 simultaneously,
 * Ktor lets only 1 trigger [refreshTokens]; the other 4 wait and reuse the new token.
 * This is guaranteed behavior from Ktor 2.x onwards.
 *
 * **Our additional protection:** The [_mutex] below guards the in-memory cache against
 * data races when [updateAccessToken], [updateRefreshToken], and [clearTokens] are called
 * concurrently from different coroutine contexts (e.g. a background sync and a foreground
 * refresh arriving at the same time).
 *
 * The combination of Ktor's internal lock + our cache mutex means:
 * - Only 1 HTTP refresh request ever reaches the server.
 * - Cache reads/writes are always consistent, no torn reads.
 */
class AppTokenProvider(
    private val localStorage: LocalStorage
) : TokenProvider {
    // Guards the in-memory cache against concurrent read/write/clear races.
    private val _mutex = Mutex()

    // Null = nothing cached: not read yet, or signed out.
    private var cachedAccessToken: String? = null
    private var cachedRefreshToken: String? = null

    override suspend fun getAccessToken(): String? =
        _mutex.withLock {
            cachedAccessToken ?: localStorage.getUserAccessToken().also { cachedAccessToken = it }
        }

    override suspend fun getRefreshToken(): String? = _mutex.withLock { currentRefreshToken() }

    // Call with _mutex held.
    private suspend fun currentRefreshToken(): String? {
        if (cachedRefreshToken == null) cachedRefreshToken = localStorage.getUserRefreshToken()
        return cachedRefreshToken
    }

    override suspend fun updateAccessToken(newToken: String) =
        _mutex.withLock {
            cachedAccessToken = newToken
            localStorage.setUserAccessToken(newToken)
        }

    override suspend fun updateRefreshToken(newToken: String) =
        _mutex.withLock {
            cachedRefreshToken = newToken
            localStorage.setUserRefreshToken(newToken)
        }

    override suspend fun replaceTokens(
        usedRefreshToken: String,
        newAccessToken: String,
        newRefreshToken: String?,
    ): Boolean =
        _mutex.withLock {
            if (currentRefreshToken() != usedRefreshToken) return@withLock false
            // Both in memory first: if storage then fails, this process keeps a working session.
            cachedAccessToken = newAccessToken
            newRefreshToken?.let {
                cachedRefreshToken = it
                localStorage.setUserRefreshToken(it)
            }
            localStorage.setUserAccessToken(newAccessToken)
            true
        }

    override suspend fun clearTokens() = _mutex.withLock { clear() }

    override suspend fun clearTokensIfCurrent(usedRefreshToken: String): Boolean =
        _mutex.withLock {
            if (currentRefreshToken() != usedRefreshToken) return@withLock false
            clear()
            true
        }

    // Call with _mutex held.
    private suspend fun clear() {
        cachedAccessToken = null
        cachedRefreshToken = null
        localStorage.removeUserAccessToken()
        localStorage.removeUserRefreshToken()
    }

    override suspend fun notifyUnauthenticated() {
        GlobalMviEvents.emit(GlobalMviEvent.Logout)
    }
}
