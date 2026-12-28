package com.kmp.base.core.storage

/**
 * True when [e] means the platform's hardware-backed key has been permanently invalidated and
 * the value stored under a key can never be decrypted again — for example after the user
 * enrolled a new biometric or the secure hardware was reset.
 *
 * This replaces a substring match on `e.message` (`contains("KeyPermanentlyInvalidated")`),
 * which matched any exception whose message merely mentioned the text — including wrappers
 * around transient I/O faults — and then wiped the entire secure store.
 */
internal expect fun isKeyInvalidationError(e: Throwable): Boolean
