package com.kmp.base.core.common.auth

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.kmp.base.core.common.util.ActivityHolder
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class AndroidBiometricAuthManager(private val context: Context) : BiometricAuthManager {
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
            val info = BiometricPrompt.PromptInfo.Builder()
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
        return BiometricResult.Error("Not implemented in demo")
    }
}
