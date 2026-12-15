package com.kmp.base.push

import com.kmp.base.core.common.sync.OutboxTask
import com.kmp.base.core.common.sync.OutboxTaskHandler
import com.kmp.base.core.common.sync.OutboxTaskType
import com.kmp.base.core.common.sync.OutboxWriter
import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Tells the backend which push token belongs to the signed-in user.
 *
 * The token goes through the outbox, so a registration made offline is retried by the background
 * sync. Signing out clears the outbox and invalidates the token, so the server stops reaching
 * this device.
 */
class PushRegistrar(
    private val currentToken: suspend () -> String?,
    private val deleteToken: suspend () -> Unit,
    private val outbox: suspend () -> OutboxWriter,
    private val drainOutbox: suspend () -> Unit,
    private val isSignedIn: () -> Boolean,
    private val scope: CoroutineScope
) {
    /** Call when a session is active. Safe to repeat: a queued registration is replaced. */
    fun register() = launchSafely("register") { currentToken()?.let { enqueue(it) } }

    /** Call when the platform issues or rotates the token. */
    fun onNewToken(token: String) = launchSafely("register rotated token") { enqueue(token) }

    /** Call on sign-out. Not awaited: deleting a token needs the network and must not block logout. */
    fun unregister() = launchSafely("unregister") { deleteToken() }

    private suspend fun enqueue(token: String) {
        // A token issued while signed out is picked up by register() after the next sign-in.
        if (!isSignedIn()) return
        outbox().replace(OutboxTaskType.REGISTER_PUSH_TOKEN, token)
        drainOutbox()
    }

    private fun launchSafely(
        action: String,
        block: suspend () -> Unit
    ) = scope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            AppLogger.w(TAG, "Push token $action failed", e)
        }
    }

    private companion object {
        const val TAG = "PushRegistrar"
    }
}

/** Sends a queued push token. A failure keeps the task in the outbox for a later retry. */
class PushTokenTaskHandler(
    private val send: suspend (token: String) -> Boolean
) : OutboxTaskHandler {
    override fun canHandle(task: OutboxTask): Boolean = task.type == OutboxTaskType.REGISTER_PUSH_TOKEN

    override suspend fun handle(task: OutboxTask): Boolean = send(task.payload)
}
