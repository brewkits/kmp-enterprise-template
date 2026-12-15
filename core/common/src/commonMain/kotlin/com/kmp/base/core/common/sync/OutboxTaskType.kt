package com.kmp.base.core.common.sync

/**
 * Strongly-typed constants for outbox task routing in [SyncWorker].
 * Each type maps to a concrete repository operation executed during background sync.
 */
object OutboxTaskType {
    const val SEND_MESSAGE = "SEND_MESSAGE"
    const val CREATE_CONVERSATION = "CREATE_CONVERSATION"
    const val UPDATE_CONVERSATION = "UPDATE_CONVERSATION"
    const val UPDATE_USER_PROFILE = "UPDATE_USER_PROFILE"
    const val DELETE_MESSAGE = "DELETE_MESSAGE"
    const val REGISTER_PUSH_TOKEN = "REGISTER_PUSH_TOKEN"
}
