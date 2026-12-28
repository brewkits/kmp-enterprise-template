package com.kmp.base.privacy

import com.kmp.base.core.common.privacy.ConsentChoices
import com.kmp.base.MapStorage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class StoredPrivacyConsentTest {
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

    @Test
    fun crashReportChoiceWaitsForTheStoredAnswerThenFollowsChanges() =
        runTest {
            val storage = MapStorage()
            val allowed = ConsentChoices(crashReports = true, decided = true)
            StoredPrivacyConsent(storage, this) {}.update(allowed)

            val seen = mutableListOf<Boolean>()
            val relaunched = StoredPrivacyConsent(storage, this) {}
            val watching = launch { relaunched.crashReportChoice().collect { seen += it } }
            advanceUntilIdle()
            relaunched.update(allowed.copy(crashReports = false))
            advanceUntilIdle()
            watching.cancel()

            // No "false" first: that would switch the SDK off for a moment at every launch.
            assertEquals(listOf(true, false), seen)
        }
}
