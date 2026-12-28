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

    /**
     * Suspends while a sign-out is still wiping the previous session. Call before signing in:
     * the login screen can already be showing, and a wipe that is still running would remove the
     * new session's tokens and data.
     */
    suspend fun awaitLogout() {}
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
    private val onLoginSuccessCallback: (String?) -> Unit = {},
    /**
     * Reads the persisted user id. [userId] used to be set only by [onLoginSuccess], so after
     * process death a signed-in session reported `userId == null`.
     */
    private val readUserId: () -> String? = { null },
) : SessionManager {
    private val _logoutMutex = Mutex()
    private val _lock = kotlinx.atomicfu.locks.SynchronizedObject()

    // In-memory cache: avoids hitting storage on every GuardedNavigator check.
    // null = not yet initialized, false = logged out, true = logged in.
    @kotlin.concurrent.Volatile
    private var _cachedIsLoggedIn: Boolean? = null

    @kotlin.concurrent.Volatile
    private var _userId: String? = null

    override val userId: String?
        get() = _userId ?: if (isLoggedIn) readUserId()?.also { _userId = it } else null

    override val isLoggedIn: Boolean
        get() = kotlinx.atomicfu.locks.synchronized(_lock) {
            _cachedIsLoggedIn ?: readIsLoggedIn().also { _cachedIsLoggedIn = it }
        }

    override fun onLoginSuccess(userId: String?) {
        kotlinx.atomicfu.locks.synchronized(_lock) {
            _cachedIsLoggedIn = true
            _userId = userId
        }
        onLoginSuccessCallback(userId)
    }

    override suspend fun awaitLogout() = _logoutMutex.withLock { }

    override suspend fun logout() =
        _logoutMutex.withLock {
            val shouldLogout = kotlinx.atomicfu.locks.synchronized(_lock) {
                if (_cachedIsLoggedIn == false) {
                    false
                } else {
                    _cachedIsLoggedIn = false
                    true
                }
            }
            if (!shouldLogout) return@withLock

            try {
                onClearData()
            } finally {
                // The UI must leave the signed-in screens even if part of the cleanup failed.
                _userId = null
                GlobalMviEvents.emit(GlobalMviEvent.Logout)
            }
        }
}
