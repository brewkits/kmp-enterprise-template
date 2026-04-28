package com.kmp.base.core.common.notification

import com.kmp.base.core.logger.AppLogger

/**
 * Routes incoming [PushPayload] to the correct [PushNotificationHandler].
 *
 * Register all feature handlers in your DI module:
 * ```kotlin
 * single {
 *     PushNotificationDispatcher(
 *         handlers = listOf(
 *             get<ChatNotificationHandler>(),
 *             get<OrderNotificationHandler>(),
 *         )
 *     )
 * }
 * ```
 *
 * Then call from your FCM service / APNs bridge:
 * ```kotlin
 * dispatcher.dispatch(payload)
 * ```
 */
class PushNotificationDispatcher(
    private val handlers: List<PushNotificationHandler> = emptyList()
) {
    /**
     * Pass the payload to each registered handler in order.
     * Stops after the first handler returns `true` (consumed).
     * @return `true` if a handler consumed the payload, `false` if unhandled.
     */
    fun dispatch(payload: PushPayload): Boolean {
        AppLogger.d(TAG, "Dispatching push type=${payload.type} id=${payload.id}")
        for (handler in handlers) {
            if (handler.handle(payload)) {
                AppLogger.d(TAG, "Handled by ${handler::class.simpleName}")
                return true
            }
        }
        AppLogger.w(TAG, "No handler for push type=${payload.type} — notification not consumed")
        return false
    }

    companion object {
        private const val TAG = "PushDispatcher"
    }
}
