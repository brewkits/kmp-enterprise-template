package com.kmp.base.core.database

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * Regression tests for the database key provider's memoisation.
 *
 * The bug these guard against: `getOrCreateKey()` had no cache and no lock, while
 * `CommonAesCrypto` called it on every encrypt/decrypt and `MyApplication` warmed the database
 * up in parallel. Two callers could both observe empty SharedPreferences and each generate a
 * fresh key; the last write won, and data already encrypted with the other key became
 * permanently unreadable — which then tripped `DatabaseManager`'s corruption recovery and
 * deleted the entire database.
 *
 * The Keystore path itself is not exercised here: Robolectric does not supply the
 * "AndroidKeyStore" JCA provider, so `KeyStore.getInstance("AndroidKeyStore")` throws. The
 * provider exposes [AndroidDatabaseSecurityKeyProvider.loadOrGenerateKey] as an internal seam
 * so the caching and locking — where the defect actually lived — can be tested directly. The
 * Keystore wrapping itself needs an instrumented test on a real device.
 */
@RunWith(RobolectricTestRunner::class)
class AndroidDatabaseSecurityKeyProviderTest {
    /**
     * Returns a different random key on every call, standing in for the un-memoised
     * generate-and-persist path. If `getOrCreateKey()` ever calls through more than once, the
     * callers disagree about the key — exactly the production failure.
     */
    private class CountingProvider(
        context: Context
    ) : AndroidDatabaseSecurityKeyProvider(context) {
        val calls = AtomicInteger(0)

        override fun loadOrGenerateKey(): ByteArray {
            calls.incrementAndGet()
            return ByteArray(32).also { SecureRandom().nextBytes(it) }
        }
    }

    private fun newProvider() = CountingProvider(ApplicationProvider.getApplicationContext())

    @Test
    fun `repeated calls return the same key and derive it once`() {
        val provider = newProvider()

        assertContentEquals(
            provider.getOrCreateKey(),
            provider.getOrCreateKey(),
            "Key must be stable across calls — a changing key makes stored data unreadable"
        )
        assertEquals(1, provider.calls.get(), "Key derivation must be memoised, not repeated")
    }

    @Test
    fun `concurrent callers all observe one identical key`() =
        runTest {
            val provider = newProvider()

            // Hit the uncached path from many threads at once. Without the lock this resolved to
            // several distinct keys; the assertions below are what that regression would break.
            val keys = withContext(Dispatchers.Default) {
                (1..64).map { async { provider.getOrCreateKey() } }.awaitAll()
            }

            val distinct = keys.map { it.toList() }.distinct()
            assertEquals(
                1,
                distinct.size,
                "Concurrent getOrCreateKey() produced ${distinct.size} different keys — " +
                    "this is the race that silently wipes the database on next launch"
            )
            assertEquals(
                1,
                provider.calls.get(),
                "Exactly one caller may run the generate path; ${provider.calls.get()} did"
            )
        }

    @Test
    fun `key is 256-bit`() {
        assertEquals(32, newProvider().getOrCreateKey().size, "Database key must be 256-bit")
    }

    @Test
    fun `only a provably permanent key loss allows generating a new key`() {
        // Generating a new key makes the existing database unreadable, after which the recovery
        // path deletes it. Every one of these really is unrecoverable…
        listOf(
            javax.crypto.AEADBadTagException("tag mismatch"),
            android.security.keystore.KeyPermanentlyInvalidatedException("lock screen reset"),
            java.security.UnrecoverableKeyException("entry unusable"),
            IllegalArgumentException("bad base-64")
        ).forEach {
            kotlin.test.assertTrue(AndroidDatabaseSecurityKeyProvider.isPermanentKeyLoss(it), it::class.simpleName)
        }
        // …while these are transient and used to wipe the user's data anyway.
        listOf(
            java.security.KeyStoreException("keystore daemon busy"),
            java.security.ProviderException("keystore operation failed"),
            IllegalStateException("not initialised"),
            RuntimeException("unexpected")
        ).forEach {
            kotlin.test.assertFalse(AndroidDatabaseSecurityKeyProvider.isPermanentKeyLoss(it), it::class.simpleName)
        }
    }
}
