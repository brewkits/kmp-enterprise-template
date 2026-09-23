package com.kmp.base.core.common.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.kmp.base.core.common.util.ActivityHolder
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.coroutines.resume

class AndroidBiometricAuthManager(
    private val context: Context
) : BiometricAuthManager {
    private val biometricManager = BiometricManager.from(context)

    override suspend fun isAvailable(): Boolean = biometricManager.canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    override suspend fun authenticate(
        title: String,
        subtitle: String,
        cryptoObject: Any?
    ): BiometricResult {
        // 🚀 BUG FIX: Dynamically retrieve the current FragmentActivity
        val activity = ActivityHolder.currentActivity.value as? FragmentActivity
            ?: return BiometricResult.Error("No valid FragmentActivity found to display biometric prompt.")

        return authenticateWithActivity(activity, title, subtitle, cryptoObject as? BiometricPrompt.CryptoObject)
    }

    private suspend fun authenticateWithActivity(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        cryptoObject: BiometricPrompt.CryptoObject? = null
    ): BiometricResult =
        suspendCancellableCoroutine { cont ->
            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (cont.isActive) cont.resume(BiometricResult.Success)
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence
                ) {
                    val result = when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON -> BiometricResult.Cancelled

                        BiometricPrompt.ERROR_HW_NOT_PRESENT,
                        BiometricPrompt.ERROR_NO_BIOMETRICS,
                        BiometricPrompt.ERROR_HW_UNAVAILABLE -> BiometricResult.NotAvailable

                        else -> BiometricResult.Error(errString.toString())
                    }
                    if (cont.isActive) cont.resume(result)
                }
            }

            val prompt = BiometricPrompt(activity, executor, callback)
            val info = BiometricPrompt.PromptInfo
                .Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText("Cancel")
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build()

            if (cryptoObject != null) {
                prompt.authenticate(info, cryptoObject)
            } else {
                prompt.authenticate(info)
            }
        }

    override suspend fun authenticateForEncryption(
        title: String,
        subtitle: String,
        keyName: String
    ): BiometricResult {
        val activity = ActivityHolder.currentActivity.value as? FragmentActivity
            ?: return BiometricResult.Error("No valid FragmentActivity found to display biometric prompt.")

        val cipher = try {
            biometricBoundCipher(keyName)
        } catch (e: Exception) {
            return BiometricResult.Error("Failed to prepare Keystore-bound cipher: ${e.message}")
        }

        return authenticateWithActivity(activity, title, subtitle, BiometricPrompt.CryptoObject(cipher))
    }

    /**
     * Returns a Cipher backed by a Keystore key with setUserAuthenticationRequired(true) — the
     * OS refuses to use this key until a biometric prompt succeeds against this exact CryptoObject,
     * so success can't be faked by hooking BiometricPrompt.AuthenticationCallback alone.
     */
    private fun biometricBoundCipher(keyName: String): Cipher {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!keyStore.containsAlias(keyName)) {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec
                .Builder(keyName, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(true)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }
        val secretKey = keyStore.getKey(keyName, null) as SecretKey
        return Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secretKey) }
    }
}
