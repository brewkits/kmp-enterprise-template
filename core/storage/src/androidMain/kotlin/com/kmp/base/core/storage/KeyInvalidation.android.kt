package com.kmp.base.core.storage

import android.security.keystore.KeyPermanentlyInvalidatedException
import java.security.UnrecoverableKeyException

// Bound on the cause-chain walk: a malformed chain can be cyclic.
private const val MAX_CAUSE_DEPTH = 16

/**
 * Walks the cause chain and matches on exception *type*, not on message text.
 *
 * Android wraps Keystore failures several layers deep (KVault → EncryptedSharedPreferences →
 * Tink → Keystore), so the invalidation exception is rarely the outermost one.
 */
internal actual fun isKeyInvalidationError(e: Throwable): Boolean {
    var current: Throwable? = e
    var depth = 0
    while (current != null && depth < MAX_CAUSE_DEPTH) {
        if (current is KeyPermanentlyInvalidatedException || current is UnrecoverableKeyException) {
            return true
        }
        current = current.cause
        depth++
    }
    return false
}
