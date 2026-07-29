package com.kmp.base.core.common.cleanup

import com.kmp.base.core.logger.AppLogger
import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.update

/**
 * Thread-safe registry for module-scoped cleanup functions that must run on logout or
 * account deletion.
 *
 * ## The Problem
 * Without a central registry every Repository.clearData() call must be manually listed in
 * the logout handler. Each new feature that persists data requires touching the logout path —
 * a friction point that's easy to forget, leading to stale data surviving across accounts.
 *
 * ## Thread-Safety
 *
 * [register], [unregister], and [reset] use atomic copy-on-write (same pattern as AppLogger's
 * tree list). The internal map is replaced atomically with a new immutable instance — there is
 * no mutable shared state. [runAll] captures a snapshot of the map before iterating, so a
 * concurrent [register] call during a logout sequence cannot cause a
 * ConcurrentModificationException and won't affect the running cleanup pass.
 *
 * ## Usage
 *
 * **Register once on app start (in your Koin module or init block):**
 * ```kotlin
 * GlobalCleanupRegistry.register("chat") {
 *     conversationRepository.clearAll()
 *     chatDao.clearAllChatData()
 * }
 * GlobalCleanupRegistry.register("user") {
 *     localStorage.clearUserAuthData()
 *     userDao.clearAll()
 * }
 * ```
 *
 * **Call on logout (in your logout handler / SessionManager):**
 * ```kotlin
 * GlobalCleanupRegistry.runAll()
 * ```
 *
 * Each handler is identified by a stable [tag] so it can be updated or removed without
 * leaving duplicates (e.g. when a Koin module is re-created in tests).
 *
 * Failures in one handler do **not** abort the others — all handlers run even if some fail.
 * Errors are logged so they are visible in crash reporting without crashing the logout flow.
 */
object GlobalCleanupRegistry {
    // Immutable map stored as an atomic reference.
    // All mutations replace the whole map atomically — no mutable shared state.
    private val _handlers = atomic(emptyMap<String, suspend () -> Unit>())

    /**
     * Registers (or replaces) a cleanup handler for the given [tag].
     *
     * Thread-safe: uses atomic CAS update.
     * Call this once per module at startup. Re-registering the same [tag] replaces
     * the previous handler — safe for Koin re-injection in tests.
     */
    fun register(
        tag: String,
        handler: suspend () -> Unit
    ) {
        _handlers.update { it + (tag to handler) }
        AppLogger.d("GlobalCleanupRegistry", "Registered cleanup handler: $tag")
    }

    /**
     * Removes the handler registered under [tag].
     *
     * Thread-safe: uses atomic CAS update.
     */
    fun unregister(tag: String) {
        _handlers.update { it - tag }
    }

    /**
     * Runs every registered handler in registration order.
     *
     * Thread-safe: takes an immutable snapshot of the handler map before iterating.
     * A concurrent [register] call cannot cause ConcurrentModificationException and
     * won't affect the running cleanup pass.
     *
     * A failing handler is logged and skipped so that other modules' data is still
     * cleared. After this call, token/session state must also be cleared by the caller
     * (e.g. [SessionManager] or logout ViewModel).
     */
    suspend fun runAll() {
        // Snapshot atomically. Handlers registered after this point are not included
        // in the current pass — they will run on the next logout.
        val snapshot = _handlers.value
        AppLogger.d("GlobalCleanupRegistry", "Running ${snapshot.size} cleanup handler(s)…")
        for ((tag, handler) in snapshot) {
            try {
                handler()
                AppLogger.d("GlobalCleanupRegistry", "✓ $tag")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger.e("GlobalCleanupRegistry", "✗ $tag cleanup failed", e)
            }
        }
        AppLogger.d("GlobalCleanupRegistry", "All cleanup handlers complete.")
    }

    /**
     * Removes all registered handlers.
     *
     * Thread-safe. Intended for tests only.
     */
    fun reset() {
        _handlers.value = emptyMap()
    }
}
