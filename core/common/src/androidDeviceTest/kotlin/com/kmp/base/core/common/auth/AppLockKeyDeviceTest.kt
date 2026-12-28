package com.kmp.base.core.common.auth

import android.content.Context
import android.security.keystore.KeyInfo
import androidx.biometric.BiometricManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The hardware-bound app-lock key on a real device.
 *
 * A biometric cannot be presented from a test, so these prove the other half: without a real
 * biometric authentication the Keystore refuses to use the key, so a forged "success" callback
 * (what hooking the prompt gives an attacker) can neither enrol nor unlock. Needs a device with
 * a strong biometric enrolled; skipped otherwise.
 *
 *   ./gradlew :core:common:connectedAndroidDeviceTest
 */
@RunWith(AndroidJUnit4::class)
class AppLockKeyDeviceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val lockKey = AppLockKey(context)

    @Before
    fun requireStrongBiometric() {
        val strong = BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        assumeTrue("No strong biometric enrolled on this device", strong == BiometricManager.BIOMETRIC_SUCCESS)
        lockKey.reset()
    }

    @After
    fun tearDown() = lockKey.reset()

    @Test
    fun theKeyIsHardwareBackedAndRequiresBiometricAuthentication() {
        lockKey.cipherForUnlock()

        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = keyStore.getKey(ALIAS, null) as SecretKey
        val info = SecretKeyFactory
            .getInstance(key.algorithm, "AndroidKeyStore")
            .getKeySpec(key, KeyInfo::class.java) as KeyInfo

        assertTrue(info.isUserAuthenticationRequired, "key usable without authentication")
        assertTrue(info.isInvalidatedByBiometricEnrollment, "key survives a new biometric enrolment")
        @Suppress("DEPRECATION")
        assertTrue(info.isInsideSecureHardware, "key is not in secure hardware")
    }

    @Test
    fun withoutARealAuthenticationTheCipherCannotEnrol() {
        // Exactly what an attacker gets by faking BiometricPrompt's success callback: the
        // cipher handed to the prompt, never authorised by the secure hardware.
        val unauthorised: Cipher = lockKey.cipherForUnlock()

        val enrolled = runCatching { lockKey.complete(unauthorised) }.getOrDefault(false)

        assertFalse(enrolled, "enrolment succeeded without a biometric")
        // Nothing was stored, so the next unlock still has to enrol with a real biometric.
        val stored = context.getSharedPreferences("app_lock_v1", Context.MODE_PRIVATE)
        assertFalse(stored.contains("sealed"), "an enrolment was persisted without a biometric")
    }

    private companion object {
        const val ALIAS = "kmpbase.app_lock.v1"
    }
}
