package com.kmp.base.data

import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.auth.BiometricResult
import com.kmp.base.core.common.util.AccountRemoval
import com.kmp.base.core.common.util.AccountRemover
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.network.NetworkClient
import io.ktor.client.request.delete
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException

/**
 * Sign-out in reverse: the server first, this device after. Wiping before the server confirmed
 * would leave the user believing an account is gone that still exists.
 */
class RemoteAccountRemover(
    private val networkClient: NetworkClient,
    private val sessionManager: SessionManager,
    /** True when the user proved it is them, or this device has no way to check. */
    private val confirmIdentity: suspend () -> Boolean,
) : AccountRemover {
    override suspend fun deleteAccount(): AccountRemoval {
        if (!confirmIdentity()) return AccountRemoval.DECLINED
        val status = requestDeletion()
        return when {
            status == null -> {
                AccountRemoval.FAILED
            }

            status.isSuccess() -> {
                sessionManager.logout()
                AccountRemoval.DELETED
            }

            status == HttpStatusCode.Conflict -> {
                AccountRemoval.NOT_EMPTY
            }

            else -> {
                AccountRemoval.FAILED
            }
        }
    }

    private suspend fun requestDeletion(): HttpStatusCode? =
        try {
            networkClient.client.delete(networkClient.getEnvironment().accountPath).status
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            AppLogger.w("Account", "The deletion request failed", e)
            null
        }
}

/** The platform's prompt; a device with no biometrics and no PIN has nothing to check with. */
suspend fun BiometricAuthManager.confirm(
    title: String,
    subtitle: String,
): Boolean = !isAvailable() || authenticate(title, subtitle) == BiometricResult.Success
