package com.kmp.base.core.common.auth

import android.os.Build
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.kmp.base.core.common.util.ActivityHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.crypto.Cipher
import kotlin.coroutines.resume
import com.kmp.base.core.logger.AppLogger

class AndroidBiometricAuthManager(
    private val context: Context
) : BiometricAuthManager {
    private val biometricManager = BiometricManager.from(context)

    // Device PIN/pattern is accepted as well: a user without an enrolled strong biometric must
    // still be able to get past the app lock. STRONG|DEVICE_CREDENTIAL is unsupported on API 28-29,
    // so older releases use WEAK|DEVICE_CREDENTIAL.
    private val unlockAuthenticators: Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        } else {
            BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        }

    override suspend fun isAvailable(): Boolean {
        val status = biometricManager.canAuthenticate(unlockAuthenticators)
        return status == BiometricManager.BIOMETRIC_SUCCESS
    }

    override suspend fun authenticate(
        title: String,
        subtitle: String,
        cryptoObject: Any?
    ): BiometricResult {
        // Dynamically retrieve the current FragmentActivity
        val activity = ActivityHolder.currentActivity.value as? FragmentActivity
            ?: return BiometricResult.Error("No valid FragmentActivity found to display biometric prompt.")

        return authenticateWithActivity(activity, title, subtitle, cryptoObject as? BiometricPrompt.CryptoObject).result
    }

    private val appLockKey by lazy { AppLockKey(context) }

    // Guard clauses, deliberately: each early return is a distinct reason the unlock cannot be
    // granted, and none may be nested inside the success path.
    @Suppress("ReturnCount")
    override suspend fun unlockWithDeviceKey(
        title: String,
        subtitle: String
    ): BiometricResult {
        // A key bound to a strong biometric needs one enrolled. Without it (PIN/pattern only,
        // or weak face unlock) fall back to the device-credential prompt, not hardware-bound.
        if (biometricManager.canAuthenticate(BIOMETRIC_STRONG) != BiometricManager.BIOMETRIC_SUCCESS) {
            return authenticate(title, subtitle)
        }
        val activity = ActivityHolder.currentActivity.value as? FragmentActivity
            ?: return BiometricResult.Error("No valid FragmentActivity found to display biometric prompt.")
        val cipher = try {
            appLockKey.cipherForUnlock()
        } catch (e: AppLockKey.Invalidated) {
            AppLogger.w(TAG, "App-lock key invalidated by a biometric change", e)
            appLockKey.reset()
            return BiometricResult.KeyInvalidated
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            AppLogger.e(TAG, "Could not prepare the app-lock key", e)
            return BiometricResult.Error("Could not prepare the app-lock key")
        }
        val outcome = authenticateWithActivity(activity, title, subtitle, BiometricPrompt.CryptoObject(cipher))
        if (outcome.result != BiometricResult.Success) return outcome.result
        // Success only if the cipher the hardware authorised really produces the enrolled
        // secret; a hooked callback without an authorised cipher ends up here as a failure.
        val authorised = outcome.cipher ?: return BiometricResult.Error("No authorised cipher returned")
        return if (runCatching { appLockKey.complete(authorised) }.getOrDefault(false)) {
            BiometricResult.Success
        } else {
            AppLogger.w(TAG, "App-lock secret did not verify")
            BiometricResult.Error("App-lock verification failed")
        }
    }

    override fun resetDeviceKey() = appLockKey.reset()

    private class PromptOutcome(
        val result: BiometricResult,
        val cipher: Cipher? = null
    )

    private suspend fun authenticateWithActivity(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        cryptoObject: BiometricPrompt.CryptoObject? = null
    ): PromptOutcome =
        // BiometricPrompt must be created and shown on the main thread ("Must be called from main
        // thread of fragment host"). Callers are suspend functions on any dispatcher: the app lock
        // happened to call from Main, a transfer confirmation from a background effect did not.
        withContext(Dispatchers.Main) { prompt(activity, title, subtitle, cryptoObject) }

    private suspend fun prompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        cryptoObject: BiometricPrompt.CryptoObject?,
    ): PromptOutcome =
        suspendCancellableCoroutine { cont ->
            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (cont.isActive) cont.resume(PromptOutcome(BiometricResult.Success, result.cryptoObject?.cipher))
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
                        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL,
                        BiometricPrompt.ERROR_HW_UNAVAILABLE -> BiometricResult.NotAvailable

                        else -> BiometricResult.Error(errString.toString())
                    }
                    if (cont.isActive) cont.resume(PromptOutcome(result))
                }
            }

            val prompt = BiometricPrompt(activity, executor, callback)
            val builder = BiometricPrompt.PromptInfo
                .Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
            if (cryptoObject != null) {
                // A Keystore-bound operation must be unlocked by a strong biometric.
                builder
                    .setAllowedAuthenticators(BIOMETRIC_STRONG)
                    .setNegativeButtonText(activity.getString(android.R.string.cancel))
            } else {
                // The platform forbids a negative button when the device credential is allowed.
                builder.setAllowedAuthenticators(unlockAuthenticators)
            }
            val info = builder.build()

            if (cryptoObject != null) {
                prompt.authenticate(info, cryptoObject)
            } else {
                prompt.authenticate(info)
            }
        }

    private companion object {
        const val TAG = "BiometricAuth"
    }
}
