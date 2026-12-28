package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.auth.BiometricResult
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Only a success of the system prompt lets money leave; anything else does not. */
@RunWith(RobolectricTestRunner::class)
class BiometricTransferAuthorizerTest {
    private val biometrics = mockk<BiometricAuthManager>()
    private val authorizer = BiometricTransferAuthorizer(biometrics)

    private fun answer(result: BiometricResult): Authorization {
        coEvery { biometrics.isAvailable() } returns true
        coEvery { biometrics.authenticate(any(), any(), any()) } returns result
        return runBlocking { authorizer.authorize("Ava Lindqvist", Money(2_500, Currency.USD)) }
    }

    @Test
    fun aSuccessApprovesAndThePromptNamesTheTransfer() {
        assertEquals(Authorization.APPROVED, answer(BiometricResult.Success))
        coVerify { biometrics.authenticate(any(), match { "$25.00" in it && "Ava Lindqvist" in it }, any()) }
    }

    @Test
    fun anythingElseDeclines() {
        assertEquals(Authorization.DECLINED, answer(BiometricResult.Cancelled))
        assertEquals(Authorization.DECLINED, answer(BiometricResult.KeyInvalidated))
    }

    @Test
    fun aDeviceWithoutAnyLockIsReportedAsSuch() {
        coEvery { biometrics.isAvailable() } returns false
        val result = runBlocking { authorizer.authorize("Ava", Money(1, Currency.USD)) }
        assertEquals(Authorization.UNAVAILABLE, result)
    }
}
