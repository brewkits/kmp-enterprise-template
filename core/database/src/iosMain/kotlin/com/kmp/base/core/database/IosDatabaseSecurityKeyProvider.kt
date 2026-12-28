package com.kmp.base.core.database

import platform.Foundation.*
import platform.Security.*
import platform.CoreFoundation.*
import platform.posix.memcpy
import kotlinx.cinterop.*
import kotlinx.cinterop.ExperimentalForeignApi
import com.kmp.base.core.common.security.DatabaseSecurityKeyProvider
import com.kmp.base.core.common.security.DatabaseKeyCorruptedException

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
public class IosDatabaseSecurityKeyProvider : DatabaseSecurityKeyProvider {
    private companion object {
        private const val KEY_SERVICE = "com.kmp.base.core.database"
        private const val KEY_ACCOUNT = "db_key_secure_v1"
        private const val KEY_SIZE_BYTES = 32
    }

    // Memoised so that concurrent callers cannot each run the read-or-generate sequence.
    // CommonAesCrypto calls getDatabaseKey() on *every* encrypt/decrypt, and the database
    // warm-up runs in parallel at startup, so without this two callers could both find the
    // Keychain empty and generate two different keys — one winning the write while the other
    // had already encrypted data with the loser.
    @kotlin.concurrent.Volatile
    private var cachedKey: ByteArray? = null
    private val keyLock = kotlinx.atomicfu.locks.SynchronizedObject()

    override fun getOrCreateKey(): ByteArray =
        cachedKey ?: kotlinx.atomicfu.locks.synchronized(keyLock) {
            cachedKey ?: loadOrGenerateKey().also { cachedKey = it }
        }

    /**
     * Builds a CoreFoundation dictionary for the Security framework.
     *
     * This has to go through [CFDictionaryCreateMutable] rather than a Kotlin map. The previous
     * implementation built a `mutableMapOf<Any?, Any?>` and wrote `map as CFDictionaryRef`:
     * `CFDictionaryRef` is `CPointer<__CFDictionary>`, so that cast can never succeed and threw
     * ClassCastException on the very first Keychain call — the compiler had been reporting
     * "This cast can never succeed" at each of those four sites. Every Keychain read and write
     * on iOS was therefore dead on arrival.
     *
     * Values created here with [CFBridgingRetain] are owned by the caller; [releaseAll] gives
     * them back. The dictionary itself is created with the standard CF callbacks so it retains
     * its keys and values for its own lifetime.
     */
    private fun buildQuery(entries: List<Pair<CFStringRef?, CFTypeRef?>>): CFMutableDictionaryRef? {
        val dict = CFDictionaryCreateMutable(
            kCFAllocatorDefault,
            entries.size.convert(),
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr
        )
        entries.forEach { (key, value) -> CFDictionaryAddValue(dict, key, value) }
        return dict
    }

    private fun releaseAll(vararg refs: CFTypeRef?) {
        refs.forEach { it?.let { ref -> CFRelease(ref) } }
    }

    private fun failKeychainRead(status: Int): Nothing =
        throw DatabaseKeyCorruptedException(
            "Keychain read failed with OSStatus $status — refusing to replace the existing database key." +
                if (status == errSecMissingEntitlement) {
                    " (errSecMissingEntitlement: the app is not code-signed, so it has no Keychain access. " +
                        "Build with ad-hoc signing, e.g. CODE_SIGN_IDENTITY=-, instead of CODE_SIGNING_ALLOWED=NO.)"
                } else {
                    ""
                }
        )

    private fun loadOrGenerateKey(): ByteArray {
        // ── 1. Try to read an existing key from the Keychain ──────────────────────────────
        val serviceRef = CFBridgingRetain(NSString.create(string = KEY_SERVICE)) as CFStringRef?
        val accountRef = CFBridgingRetain(NSString.create(string = KEY_ACCOUNT)) as CFStringRef?

        try {
            val readQuery = buildQuery(
                listOf(
                    kSecClass to kSecClassGenericPassword,
                    kSecAttrService to serviceRef,
                    kSecAttrAccount to accountRef,
                    kSecReturnData to kCFBooleanTrue,
                    kSecMatchLimit to kSecMatchLimitOne
                )
            )

            try {
                memScoped {
                    val result = alloc<CFTypeRefVar>()
                    val status = SecItemCopyMatching(readQuery, result.ptr)
                    if (status == errSecSuccess) {
                        val data = CFBridgingRelease(result.value) as? NSData
                        if (data != null && data.length.toInt() == KEY_SIZE_BYTES) {
                            val bytes = ByteArray(KEY_SIZE_BYTES)
                            bytes.usePinned { pin ->
                                memcpy(pin.addressOf(0), data.bytes, KEY_SIZE_BYTES.toULong())
                            }
                            return bytes
                        }
                        // Present but the wrong size: genuinely unusable, fall through and regenerate.
                    } else if (status != errSecItemNotFound) {
                        // Transient/unknown failure (e.g. errSecInteractionNotAllowed before first
                        // unlock). The key may well exist, so generating + SecItemDelete below
                        // would destroy it and later purge the database. Fail instead.
                        failKeychainRead(status)
                    }
                }
            } finally {
                releaseAll(readQuery)
            }

            // ── 2. Generate a new 256-bit key ─────────────────────────────────────────────
            //
            // There is deliberately NO fallback here. The previous implementation dropped to
            // kotlin.random.Random.Default when SecRandomCopyBytes failed — a non-cryptographic
            // PRNG — and used its output as the database encryption key, silently and with no
            // indication anything was wrong. Failing to obtain secure entropy must abort, never
            // downgrade: an unreadable database is recoverable, a predictably-keyed one is not.
            val newKey = ByteArray(KEY_SIZE_BYTES)
            val randomStatus = newKey.usePinned { pin ->
                SecRandomCopyBytes(kSecRandomDefault, KEY_SIZE_BYTES.toULong(), pin.addressOf(0))
            }
            if (randomStatus != 0) {
                throw DatabaseKeyCorruptedException(
                    "SecRandomCopyBytes failed with OSStatus $randomStatus — cannot generate a " +
                        "secure database key. Refusing to fall back to a non-cryptographic RNG."
                )
            }

            // ── 3. Persist it, device-only, available after first unlock ──────────────────
            val nsData = newKey.usePinned { pin ->
                NSData.dataWithBytes(pin.addressOf(0), KEY_SIZE_BYTES.toULong())
            }
            val dataRef = CFBridgingRetain(nsData)

            val deleteQuery = buildQuery(
                listOf(
                    kSecClass to kSecClassGenericPassword,
                    kSecAttrService to serviceRef,
                    kSecAttrAccount to accountRef
                )
            )
            val saveQuery = buildQuery(
                listOf(
                    kSecClass to kSecClassGenericPassword,
                    kSecAttrService to serviceRef,
                    kSecAttrAccount to accountRef,
                    kSecValueData to dataRef,
                    kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
                )
            )

            try {
                // Remove any stale/partial entry so SecItemAdd cannot fail with errSecDuplicateItem.
                SecItemDelete(deleteQuery)

                // The OSStatus MUST be checked. Ignoring it meant a failed Keychain write still
                // returned the key to the caller: the database would be created and encrypted
                // with a key that was never persisted, so the next launch would generate a
                // different one, fail to decrypt, and hit DatabaseManager's deleteDatabase()
                // recovery path — wiping all local data. Fail loudly instead.
                val addStatus = SecItemAdd(saveQuery, null)
                if (addStatus != errSecSuccess) {
                    throw DatabaseKeyCorruptedException(
                        "Failed to persist the database key to the Keychain (OSStatus $addStatus). " +
                            "Continuing would encrypt the database with a key that cannot be recovered."
                    )
                }
            } finally {
                releaseAll(deleteQuery, saveQuery, dataRef)
            }

            return newKey
        } finally {
            releaseAll(serviceRef, accountRef)
        }
    }
}
