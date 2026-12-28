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

    @Test
    fun `a refresh replaces the tokens only while its session is current`() =
        runTest {
            val storage = MemoryStorage()
            val provider = AppTokenProvider(storage)
            provider.updateAccessToken("a")
            provider.updateRefreshToken("r")

            assertTrue(provider.replaceTokens("r", "a2", "r2"))
            assertEquals("a2", AppTokenProvider(storage).getAccessToken())
            assertEquals("r2", AppTokenProvider(storage).getRefreshToken())

            // No rotation: the refresh token stays.
            assertTrue(provider.replaceTokens("r2", "a3", null))
            assertEquals("r2", provider.getRefreshToken())

            assertEquals(false, provider.replaceTokens("r", "late", "late"))
            assertEquals("a3", provider.getAccessToken())

            provider.clearTokens()
            assertEquals(false, provider.replaceTokens("r2", "late", "late"))
            assertTrue(storage.values.isEmpty())
        }

    @Test
    fun `a rejected refresh clears only its own session`() =
        runTest {
            val provider = AppTokenProvider(MemoryStorage())
            provider.updateAccessToken("a")
            provider.updateRefreshToken("r")

            assertEquals(false, provider.clearTokensIfCurrent("previous"))
            assertEquals("a", provider.getAccessToken())
            assertTrue(provider.clearTokensIfCurrent("r"))
            assertNull(provider.getAccessToken())
        }
}
