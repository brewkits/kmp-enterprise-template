package com.kmp.base.feature.login.data.remote

import com.kmp.base.core.storage.SecureStorage
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppTokenProviderTest {
    private class MemoryStorage : SecureStorage {
        val values = mutableMapOf<String, Any>()
        var reads = 0

        override suspend fun saveString(
            key: String,
            value: String
        ) {
            values[key] = value
        }

        override suspend fun getString(key: String): String? {
            reads++
            return values[key] as String?
        }

        override suspend fun saveInt(
            key: String,
            value: Int
        ) {
            values[key] = value
        }

        override suspend fun getInt(key: String) = values[key] as Int?

        override suspend fun saveBoolean(
            key: String,
            value: Boolean
        ) {
            values[key] = value
        }

        override suspend fun getBoolean(key: String) = values[key] as Boolean?

        override suspend fun saveLong(
            key: String,
            value: Long
        ) {
            values[key] = value
        }

        override suspend fun getLong(key: String) = values[key] as Long?

        override suspend fun remove(key: String) {
            values.remove(key)
        }

        override suspend fun clear() = values.clear()

        override suspend fun exists(key: String) = key in values
    }

    @Test
    fun `tokens are persisted and served from memory afterwards`() =
        runTest {
            val storage = MemoryStorage()
            AppTokenProvider(storage).apply {
                updateAccessToken("a")
                updateRefreshToken("r")
            }
            val restarted = AppTokenProvider(storage)

            assertEquals("a", restarted.getAccessToken())
            assertEquals("r", restarted.getRefreshToken())
            val reads = storage.reads
            restarted.getAccessToken()
            restarted.getRefreshToken()
            assertEquals(reads, storage.reads)
        }

    @Test
    fun `clearing removes both the stored and the cached tokens`() =
        runTest {
            val storage = MemoryStorage()
            val provider = AppTokenProvider(storage)
            provider.updateAccessToken("a")
            provider.updateRefreshToken("r")

            provider.clearTokens()

            assertNull(provider.getAccessToken())
            assertNull(provider.getRefreshToken())
            assertTrue(storage.values.isEmpty())
        }
}
