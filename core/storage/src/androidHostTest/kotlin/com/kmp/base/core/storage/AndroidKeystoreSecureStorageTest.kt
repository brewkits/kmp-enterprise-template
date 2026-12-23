package com.kmp.base.core.storage

import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AndroidKeystoreSecureStorageTest {
    /** Software AES-GCM + HMAC with the same layout as KeystoreEntryCipher. */
    private class JcaCipher : EntryCipher {
        private val aes = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        private val hmac = SecretKeySpec(ByteArray(32) { it.toByte() }, "HmacSHA256")

        override fun entryName(key: String): String =
            Mac
                .getInstance("HmacSHA256")
                .apply { init(hmac) }
                .doFinal(key.encodeToByteArray())
                .toHex()

        override fun seal(
            entryName: String,
            plaintext: ByteArray
        ): ByteArray {
            val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, aes, GCMParameterSpec(128, iv))
            c.updateAAD(entryName.encodeToByteArray())
            return iv + c.doFinal(plaintext)
        }

        override fun open(
            entryName: String,
            sealed: ByteArray
        ): ByteArray {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, aes, GCMParameterSpec(128, sealed, 0, 12))
            c.updateAAD(entryName.encodeToByteArray())
            return c.doFinal(sealed, 12, sealed.size - 12)
        }
    }

    private val prefs = InMemoryPrefs()
    private val cipher = JcaCipher()

    private fun storage(migration: Migration? = null): AndroidKeystoreSecureStorage {
        val io = Dispatchers.Unconfined
        return AndroidKeystoreSecureStorage(prefs, cipher, migration, io)
    }

    @Test
    fun `typed values round-trip`() =
        runTest {
            val s = storage()
            s.saveString("token", "abc")
            s.saveInt("count", -7)
            s.saveBoolean("flag", true)
            s.saveLong("ts", 1_707_660_000_000L)

            assertEquals("abc", s.getString("token"))
            assertEquals(-7, s.getInt("count"))
            assertEquals(true, s.getBoolean("flag"))
            assertEquals(1_707_660_000_000L, s.getLong("ts"))
            assertTrue(s.exists("token"))
        }

    @Test
    fun `neither key names nor values are stored in the clear`() =
        runTest {
            storage().saveString("access_token", "secret-value")

            val raw = prefs.all.entries.single()
            assertFalse(raw.key.contains("access_token"))
            assertFalse((raw.value as String).contains("secret-value"))
        }

    @Test
    fun `a value moved to another entry fails authentication and is discarded`() =
        runTest {
            val s = storage()
            s.saveString("a", "one")
            s.saveString("b", "two")
            val nameA = cipher.entryName("a")
            val nameB = cipher.entryName("b")
            prefs.edit().putString(nameB, prefs.getString(nameA, null)).commit()

            assertNull(s.getString("b"))
            assertFalse(s.exists("b"))
            assertEquals("one", s.getString("a"))
        }

    @Test
    fun `reading with the wrong type returns null`() =
        runTest {
            val s = storage()
            s.saveInt("n", 5)

            assertNull(s.getString("n"))
            assertNull(s.getBoolean("n"))
        }

    @Test
    fun `remove and clear`() =
        runTest {
            val s = storage()
            s.saveString("a", "1")
            s.saveString("b", "2")
            s.remove("a")
            assertNull(s.getString("a"))
            s.clear()
            assertNull(s.getString("b"))
        }

    @Test
    fun `legacy entries are migrated once, before the first read, without overwriting newer values`() =
        runTest {
            var runs = 0
            val legacy = mapOf("access_token" to "old", "theme" to "dark", "launches" to 3, "seen" to true, "x" to 1.5f)
            val s = storage { target ->
                runs++
                target.put("access_token", AndroidKeystoreSecureStorage.TYPE_STRING, "rotated")
                LegacyStoreMigration.copyAll(legacy, target)
            }

            assertEquals("rotated", s.getString("access_token"))
            assertEquals("dark", s.getString("theme"))
            assertEquals(3, s.getInt("launches"))
            assertEquals(true, s.getBoolean("seen"))
            assertNull(s.getString("x"))
            s.getString("theme")
            assertEquals(1, runs)
        }

    @Test
    fun `longs that the legacy storage kept as strings are still readable`() =
        runTest {
            val s = storage { target -> LegacyStoreMigration.copyAll(mapOf("ts" to "1700000000000"), target) }

            assertEquals(1_700_000_000_000L, s.getLong("ts"))
        }
}

private typealias Migration = suspend (AndroidKeystoreSecureStorage) -> Unit

private typealias PrefsListener = SharedPreferences.OnSharedPreferenceChangeListener

/** Minimal synchronous SharedPreferences for JVM unit tests. */
private class InMemoryPrefs : SharedPreferences {
    private val map = linkedMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = map.toMutableMap()

    override fun getString(
        key: String?,
        defValue: String?
    ): String? = map[key] as? String ?: defValue

    override fun getStringSet(
        key: String?,
        defValues: MutableSet<String>?
    ): MutableSet<String>? = defValues

    override fun getInt(
        key: String?,
        defValue: Int
    ): Int = defValue

    override fun getLong(
        key: String?,
        defValue: Long
    ): Long = defValue

    override fun getFloat(
        key: String?,
        defValue: Float
    ): Float = defValue

    override fun getBoolean(
        key: String?,
        defValue: Boolean
    ): Boolean = defValue

    override fun contains(key: String?): Boolean = map.containsKey(key)

    override fun edit(): SharedPreferences.Editor =
        object : SharedPreferences.Editor {
            private val puts = linkedMapOf<String, String?>()
            private val removes = mutableSetOf<String>()
            private var clear = false

            override fun putString(
                key: String,
                value: String?
            ) = apply { puts[key] = value }

            override fun putStringSet(
                key: String?,
                values: MutableSet<String>?
            ) = this

            override fun putInt(
                key: String?,
                value: Int
            ) = this

            override fun putLong(
                key: String?,
                value: Long
            ) = this

            override fun putFloat(
                key: String?,
                value: Float
            ) = this

            override fun putBoolean(
                key: String?,
                value: Boolean
            ) = this

            override fun remove(key: String) = apply { removes += key }

            override fun clear() = apply { clear = true }

            override fun commit(): Boolean {
                if (clear) map.clear()
                removes.forEach { map.remove(it) }
                map.putAll(puts)
                return true
            }

            override fun apply() {
                commit()
            }
        }

    override fun registerOnSharedPreferenceChangeListener(listener: PrefsListener?) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(listener: PrefsListener?) = Unit
}
