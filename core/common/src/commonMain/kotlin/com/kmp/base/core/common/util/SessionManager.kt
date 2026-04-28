package com.kmp.base.core.common.util

import com.kmp.base.core.common.mvi.GlobalMviEvents
import com.kmp.base.core.common.mvi.GlobalMviEvent
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Core interface for managing user session.
 * Decouples features from specific Auth/User implementations.
 */
interface SessionManager {
    /** True if a user session is currently active. */
    val isLoggedIn: Boolean

    /** The ID of the currently authenticated user, or null if not logged in. */
    val userId: String?

    /** Must be called after a successful login to activate the session. */
    fun onLoginSuccess(userId: String? = null)

    suspend fun logout()
}

/**
 * Production implementation of [SessionManager].
 *
 * ## Process Death resistance
 * [isLoggedIn] derives truth from encrypted storage (presence of access token) via [readIsLoggedIn],
 * not from an in-memory flag. On OS-kill and restart, the correct session state is recovered.
 *
 * ## Logout Race Condition (Thundering Herd)
 * When 5 simultaneous API calls all return 401, Ktor calls [notifyUnauthenticated] → [logout]
 * 5 times concurrently. Without protection, [onClearData] (which deletes the Room DB, KVault,
 * and in-memory caches) runs 5 times in parallel — risking:
 *  - SQLiteDatabaseLockedException
 *  - KVault Keychain concurrent write failures
 *  - Double-broadcast of GlobalMviEvent.Logout causing UI to navigate to Login twice
 *
 * Fix: [_logoutMutex] ensures only 1 coroutine executes the logout body at a time.
 * The `_cachedIsLoggedIn == false` guard makes subsequent calls no-ops (idempotent).
 */
class SessionManagerImpl(
    /** Read session state from persistent encrypted storage (token existence check). */
    private val readIsLoggedIn: () -> Boolean = { false },
    private val onClearData: suspend () -> Unit,
) : SessionManager {
    private val _logoutMutex = Mutex()

    // In-memory cache: avoids hitting storage on every GuardedNavigator check.
    // null = not yet initialized, false = logged out, true = logged in.
    @kotlin.concurrent.Volatile
    private var _cachedIsLoggedIn: Boolean? = null

    @kotlin.concurrent.Volatile
    override var userId: String? = null
        private set

    override val isLoggedIn: Boolean
        get() = _cachedIsLoggedIn ?: readIsLoggedIn().also { _cachedIsLoggedIn = it }

    override fun onLoginSuccess(userId: String?) {
        _cachedIsLoggedIn = true
        this.userId = userId
    }

    override suspend fun logout() =
        _logoutMutex.withLock {
            // Idempotent: if already logged out (by a concurrent call racing here),
            // skip the whole cleanup to prevent double-delete of DB/KVault data.
            if (_cachedIsLoggedIn == false) return@withLock

            _cachedIsLoggedIn = false
            // 1. Clear all local data (DB, Prefs, tokens, etc.) — exactly once
            onClearData()
            // 2. Broadcast system-wide logout event — exactly once
            GlobalMviEvents.emit(GlobalMviEvent.Logout)
        }
}
