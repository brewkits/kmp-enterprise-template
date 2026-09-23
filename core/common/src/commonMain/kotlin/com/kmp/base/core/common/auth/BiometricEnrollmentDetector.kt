package com.kmp.base.core.common.auth

import com.kmp.base.core.logger.AppLogger

/**
 * Storage adapter for the biometric enrollment baseline token.
 *
 * Implemented per-platform:
 * - Android: KeyStore-backed (detects enrollment via [KeyPermanentlyInvalidatedException])
 * - iOS: NSUserDefaults ([LAContext.evaluatedPolicyDomainState])
 *
 * Implemented as a fake in tests.
 */
interface BiometricEnrollmentStore {
    /**
     * Returns the last saved baseline token, or `null` if none has been stored yet
     * (first app run or after a reset).
     */
    fun loadBaseline(): String?

    /**
     * Persists [token] as the new baseline for future comparisons.
     */
    fun saveBaseline(token: String)

    /**
     * Returns an opaque token that represents the *current* enrolled biometrics state,
     * or `null` if the state cannot be determined (hardware unavailable, permission denied).
     *
     * Implementations may throw; callers must handle exceptions.
     */
    fun currentToken(): String?
}

/**
 * Stateless detector that compares the current biometric enrollment state against a
 * stored baseline. All I/O is delegated to [BiometricEnrollmentStore] so the comparison
 * logic is fully unit-testable without any Android/iOS platform dependencies.
 *
 * ## Protocol
 *
 * | Current token  | Stored baseline | Result  | Side-effect               |
 * |----------------|-----------------|---------|---------------------------|
 * | null           | any             | `false` | none (unavailable)        |
 * | "A"            | null            | `false` | saves "A" as new baseline |
 * | "A"            | "A"             | `false` | none (unchanged)          |
 * | "B"            | "A"             | `true`  | saves "B" as new baseline |
 * | store throws   | —               | `false` | none (fail-safe)          |
 */
class BiometricEnrollmentDetector(
    private val store: BiometricEnrollmentStore
) {
    /**
     * Returns `true` if the enrolled biometrics have changed since the last call.
     * Always returns `false` on the first call (baseline establishment).
     * Never throws — all exceptions are caught and treated as "no change" to avoid
     * locking users out due to a transient platform error.
     */
    fun hasChanged(): Boolean {
        val current = try {
            store.currentToken()
        } catch (e: Exception) {
            AppLogger.e("BiometricEnrollmentDetector", "Failed to read current token — treating as no change", e)
            return false
        } ?: return false // Hardware unavailable

        return try {
            val baseline = store.loadBaseline()
            when {
                baseline == null -> {
                    // First run — establish baseline, report no change.
                    store.saveBaseline(current)
                    false
                }

                current != baseline -> {
                    // Enrollment changed — update baseline for next comparison.
                    AppLogger.w(
                        "BiometricEnrollmentDetector",
                        "Biometric enrollment changed (baseline ≠ current) — revoking cached auth."
                    )
                    store.saveBaseline(current)
                    true
                }

                else -> {
                    false
                }
            }
        } catch (e: Exception) {
            AppLogger.e("BiometricEnrollmentDetector", "Failed to compare baselines — treating as no change", e)
            false
        }
    }
}
