package com.kmp.base.core.database

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kmp.base.core.common.security.DatabaseKeyCorruptedException
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.security.ProviderException
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/**
 * Losing the database key loses the user's data, so a new key may replace the stored one only when
 * the stored one can never be read again.
 */
@RunWith(RobolectricTestRunner::class)
class DatabaseKeyWrappingTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("db_security_prefs", Context.MODE_PRIVATE)

    /** A new provider each time, as after a restart: nothing is remembered in memory. */
    private fun keyAfterRestart() = AndroidDatabaseSecurityKeyProvider(context).getOrCreateKey()

    @Before
    fun setUp() = FakeAndroidKeyStore.install()

    @After
    fun tearDown() = FakeAndroidKeyStore.uninstall()

    @Test
    fun `the same key comes back after a restart`() {
        val first = keyAfterRestart()
        assertEquals(32, first.size)
        assertContentEquals(first, keyAfterRestart())
    }

    @Test
    fun `the key is stored only wrapped`() {
        val key = keyAfterRestart()
        val stored = java.util.Base64
            .getMimeDecoder()
            .decode(prefs.getString("encrypted_db_key", null))
        assertFalse(stored.toList().windowed(key.size).any { it == key.toList() })
    }

    @Test
    fun `a Keystore that fails for now does not cost the user their database`() {
        val key = keyAfterRestart()
        FakeAndroidKeyStore.failure = ProviderException("Keystore daemon restarting")
        assertFailsWith<DatabaseKeyCorruptedException> { keyAfterRestart() }

        FakeAndroidKeyStore.failure = null
        assertContentEquals(key, keyAfterRestart())
    }

    @Test
    fun `a master key that is gone for good gives way to a new one`() {
        val lost = keyAfterRestart()
        FakeAndroidKeyStore.keys.clear()
        val fresh = keyAfterRestart()

        assertFalse(lost.contentEquals(fresh))
        assertContentEquals(fresh, keyAfterRestart())
    }

    @Test
    fun `a damaged entry gives way to a new one`() {
        keyAfterRestart()
        prefs.edit().putString("db_key_iv", "%%%not base64%%%").commit()
        assertContentEquals(keyAfterRestart(), keyAfterRestart())
    }
}
