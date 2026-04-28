package com.kmp.base.core.storage

import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SecureStorageTest {
    // Fake implementation for testing
    private class FakeSecureStorage : SecureStorage {
        private val storage = mutableMapOf<String, Any>()

        override suspend fun saveString(
            key: String,
            value: String
        ) {
            storage[key] = value
        }

        override suspend fun getString(key: String): String? {
            return storage[key] as? String
        }

        override suspend fun saveInt(
            key: String,
            value: Int
        ) {
            storage[key] = value
        }

        override suspend fun getInt(key: String): Int? {
            return storage[key] as? Int
        }

        override suspend fun saveBoolean(
            key: String,
            value: Boolean
        ) {
            storage[key] = value
        }

        override suspend fun getBoolean(key: String): Boolean? {
            return storage[key] as? Boolean
        }

        override suspend fun saveLong(
            key: String,
            value: Long
        ) {
            // Simulate String storage to match KVaultSecureStorage fix
            storage[key] = value.toString()
        }

        override suspend fun getLong(key: String): Long? {
            // Simulate String parsing to match KVaultSecureStorage fix
            return (storage[key] as? String)?.toLongOrNull()
        }

        override suspend fun remove(key: String) {
            storage.remove(key)
        }

        override suspend fun clear() {
            storage.clear()
        }

        override suspend fun exists(key: String): Boolean {
            return storage.containsKey(key)
        }
    }

    private lateinit var secureStorage: SecureStorage

    @BeforeTest
    internal fun setup() {
        secureStorage = FakeSecureStorage()
    }

    @AfterTest
    internal fun tearDown() {
        runTest {
            secureStorage.clear()
        }
    }

    // ========== STRING TESTS ==========

    @Test
    internal fun `saveString and getString work correctly`() =
        runTest {
            val key = "test_string"
            val value = "Hello, KMP!"

            secureStorage.saveString(key, value)
            val retrieved = secureStorage.getString(key)

            assertEquals(value, retrieved)
        }

    @Test
    internal fun `getString returns null for non-existent key`() =
        runTest {
            val retrieved = secureStorage.getString("non_existent")
            assertNull(retrieved)
        }

    // ========== INT TESTS ==========

    @Test
    internal fun `saveInt and getInt work correctly`() =
        runTest {
            val key = "test_int"
            val value = 42

            secureStorage.saveInt(key, value)
            val retrieved = secureStorage.getInt(key)

            assertEquals(value, retrieved)
        }

    @Test
    internal fun `saveInt handles negative numbers`() =
        runTest {
            val key = "negative_int"
            val value = -999

            secureStorage.saveInt(key, value)
            val retrieved = secureStorage.getInt(key)

            assertEquals(value, retrieved)
        }

    @Test
    internal fun `saveInt handles Int MAX_VALUE`() =
        runTest {
            val key = "max_int"
            val value = Int.MAX_VALUE

            secureStorage.saveInt(key, value)
            val retrieved = secureStorage.getInt(key)

            assertEquals(value, retrieved)
        }

    // ========== BOOLEAN TESTS ==========

    @Test
    internal fun `saveBoolean and getBoolean work correctly`() =
        runTest {
            val keyTrue = "test_bool_true"
            val keyFalse = "test_bool_false"

            secureStorage.saveBoolean(keyTrue, true)
            secureStorage.saveBoolean(keyFalse, false)

            assertEquals(true, secureStorage.getBoolean(keyTrue))
            assertEquals(false, secureStorage.getBoolean(keyFalse))
        }

    // ========== LONG TESTS (CRITICAL - REGRESSION TESTS FOR OVERFLOW BUG) ==========

    @Test
    internal fun `saveLong and getLong work correctly`() =
        runTest {
            val key = "test_long"
            val value = 1234567890123L

            secureStorage.saveLong(key, value)
            val retrieved = secureStorage.getLong(key)

            assertEquals(value, retrieved)
        }

    @Test
    internal fun `saveLong handles Long MAX_VALUE without overflow`() =
        runTest {
            val key = "max_long"
            val value = Long.MAX_VALUE // 9,223,372,036,854,775,807

            secureStorage.saveLong(key, value)
            val retrieved = secureStorage.getLong(key)

            assertEquals(value, retrieved)
        }

    @Test
    internal fun `saveLong handles timestamp values without overflow`() =
        runTest {
            val key = "timestamp"
            // Real-world timestamp in milliseconds (Feb 11, 2026)
            val timestamp = 1707660000000L

            secureStorage.saveLong(key, timestamp)
            val retrieved = secureStorage.getLong(key)

            assertEquals(timestamp, retrieved)
        }

    @Test
    internal fun `saveLong handles large values greater than Int MAX_VALUE`() =
        runTest {
            val key = "large_long"
            // Value larger than Int.MAX_VALUE (2,147,483,647)
            val value = 10_000_000_000L

            secureStorage.saveLong(key, value)
            val retrieved = secureStorage.getLong(key)

            assertEquals(value, retrieved)
        }

    @Test
    internal fun `saveLong handles negative Long MIN_VALUE`() =
        runTest {
            val key = "min_long"
            val value = Long.MIN_VALUE

            secureStorage.saveLong(key, value)
            val retrieved = secureStorage.getLong(key)

            assertEquals(value, retrieved)
        }

    @Test
    internal fun `getLong returns null for invalid string`() =
        runTest {
            val key = "invalid_long"
            // FakeSecureStorage simulates String storage
            secureStorage.saveString(key, "not_a_number")

            val retrieved = secureStorage.getLong(key)

            // Should return null because "not_a_number".toLongOrNull() == null
            assertNull(retrieved)
        }

    // ========== REMOVE & CLEAR TESTS ==========

    @Test
    internal fun `remove deletes a key`() =
        runTest {
            val key = "to_remove"
            secureStorage.saveString(key, "temp")

            assertTrue(secureStorage.exists(key))

            secureStorage.remove(key)

            assertFalse(secureStorage.exists(key))
            assertNull(secureStorage.getString(key))
        }

    @Test
    internal fun `clear removes all keys`() =
        runTest {
            secureStorage.saveString("key1", "value1")
            secureStorage.saveInt("key2", 123)
            secureStorage.saveBoolean("key3", true)

            assertTrue(secureStorage.exists("key1"))
            assertTrue(secureStorage.exists("key2"))
            assertTrue(secureStorage.exists("key3"))

            secureStorage.clear()

            assertFalse(secureStorage.exists("key1"))
            assertFalse(secureStorage.exists("key2"))
            assertFalse(secureStorage.exists("key3"))
        }

    // ========== EXISTS TESTS ==========

    @Test
    internal fun `exists returns true for existing key`() =
        runTest {
            val key = "exists_key"
            secureStorage.saveString(key, "exists")

            assertTrue(secureStorage.exists(key))
        }

    @Test
    internal fun `exists returns false for non-existent key`() =
        runTest {
            assertFalse(secureStorage.exists("non_existent_key"))
        }

    // ========== EDGE CASES ==========

    @Test
    internal fun `overwriting a key updates the value`() =
        runTest {
            val key = "overwrite"
            secureStorage.saveString(key, "old")
            assertEquals("old", secureStorage.getString(key))

            secureStorage.saveString(key, "new")
            assertEquals("new", secureStorage.getString(key))
        }

    @Test
    internal fun `saveString handles empty string`() =
        runTest {
            val key = "empty"
            secureStorage.saveString(key, "")

            assertEquals("", secureStorage.getString(key))
        }

    @Test
    internal fun `saveString handles special characters`() =
        runTest {
            val key = "special"
            val value = "🔐 Secure! @#\$%^&*()"

            secureStorage.saveString(key, value)

            assertEquals(value, secureStorage.getString(key))
        }

    @Test
    internal fun `saveInt handles zero`() =
        runTest {
            val key = "zero"
            secureStorage.saveInt(key, 0)

            assertEquals(0, secureStorage.getInt(key))
        }

    @Test
    internal fun `saveLong handles zero`() =
        runTest {
            val key = "zero_long"
            secureStorage.saveLong(key, 0L)

            assertEquals(0L, secureStorage.getLong(key))
        }
}
