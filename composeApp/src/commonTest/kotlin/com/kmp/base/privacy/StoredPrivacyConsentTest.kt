package com.kmp.base.privacy

import com.kmp.base.core.common.privacy.ConsentChoices
import com.kmp.base.core.storage.SecureStorage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class StoredPrivacyConsentTest {
    private class MapStorage : SecureStorage {
        val values = mutableMapOf<String, Any>()

        override suspend fun saveString(
            key: String,
            value: String,
        ) {
            values[key] = value
        }

        override suspend fun getString(key: String) = values[key] as? String

        override suspend fun saveInt(
            key: String,
            value: Int,
        ) {
            values[key] = value
        }

        override suspend fun getInt(key: String) = values[key] as? Int

        override suspend fun saveBoolean(
            key: String,
            value: Boolean,
        ) {
            values[key] = value
        }

        override suspend fun getBoolean(key: String) = values[key] as? Boolean

        override suspend fun saveLong(
            key: String,
            value: Long,
        ) {
            values[key] = value
        }

        override suspend fun getLong(key: String) = values[key] as? Long

        override suspend fun remove(key: String) {
            values.remove(key)
        }

        override suspend fun clear() = values.clear()

        override suspend fun exists(key: String) = key in values
    }

    @Test
    fun aFreshInstallSharesNothingAndTellsTheSdksSo() =
        runTest {
            val applied = mutableListOf<ConsentChoices>()
            val consent = StoredPrivacyConsent(MapStorage(), this) { applied += it }
            advanceUntilIdle()

            assertEquals(ConsentChoices(), consent.choices.value)
            assertEquals(listOf(ConsentChoices()), applied)
        }

    @Test
    fun aChoiceIsKeptAcrossLaunchesAndAppliedEachTime() =
        runTest {
            val storage = MapStorage()
            val applied = mutableListOf<ConsentChoices>()
            StoredPrivacyConsent(storage, this) { applied += it }
                .update(ConsentChoices(analytics = true, crashReports = false, decided = true))

            // The next launch reads it back and applies it before anything is sent.
            val relaunched = StoredPrivacyConsent(storage, this) { applied += it }
            advanceUntilIdle()

            assertEquals(ConsentChoices(analytics = true, decided = true), relaunched.choices.value)
            assertEquals(ConsentChoices(analytics = true, decided = true), applied.last())
        }
}
