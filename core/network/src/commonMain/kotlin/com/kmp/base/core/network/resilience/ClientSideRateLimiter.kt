package com.kmp.base.core.network.resilience

import com.kmp.base.core.logger.AppLogger
import kotlinx.datetime.Clock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Client-side rate limiter using a sliding-window counter.
 *
 * Primarily used to protect sensitive endpoints (e.g. login) from local brute-force attempts.
 * This complements server-side rate limiting and provides immediate, offline protection.
 *
 * Usage:
 * ```kotlin
 * val limiter = ClientSideRateLimiter("login", maxAttempts = 5, windowMs = 300_000)
 * if (!limiter.checkAndRecord()) {
 *     val cooldown = limiter.remainingCooldownMs()
 *     showError("Too many attempts. Try again in ${cooldown / 1000}s.")
 *     return
 * }
 * // proceed with the request
 * ```
 */
class ClientSideRateLimiter(
    val name: String,
    private val maxAttempts: Int = 5,
    private val windowMs: Long = 300_000L, // 5 minutes
) {
    private val mutex = Mutex()
    private val attempts = mutableListOf<Long>()

    /**
     * Checks if a new attempt is allowed. Records the attempt if allowed.
     * @return true if the attempt is allowed; false if the rate limit is exceeded.
     */
    suspend fun checkAndRecord(): Boolean =
        mutex.withLock {
            prune()
            if (attempts.size >= maxAttempts) {
                AppLogger.w("RateLimiter[$name]", "Rate limit exceeded: ${attempts.size}/$maxAttempts in window")
                return false
            }
            attempts += Clock.System.now().toEpochMilliseconds()
            return true
        }

    /** Milliseconds until the oldest attempt ages out and the next attempt becomes allowed. */
    suspend fun remainingCooldownMs(): Long =
        mutex.withLock {
            prune()
            if (attempts.size < maxAttempts) return 0L
            val oldest = attempts.firstOrNull() ?: return 0L
            return maxOf(0L, windowMs - (Clock.System.now().toEpochMilliseconds() - oldest))
        }

    /** Number of attempts remaining before the limit is hit. */
    suspend fun remainingAttempts(): Int =
        mutex.withLock {
            prune()
            return maxOf(0, maxAttempts - attempts.size)
        }

    suspend fun reset() =
        mutex.withLock {
            attempts.clear()
            AppLogger.d("RateLimiter[$name]", "manually reset")
        }

    private fun prune() {
        val cutoff = Clock.System.now().toEpochMilliseconds() - windowMs
        attempts.removeAll { it <= cutoff }
    }
}
