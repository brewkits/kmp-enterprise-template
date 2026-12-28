package com.kmp.base.push

import com.kmp.base.core.storage.SecureStorage
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/** When the app may explain and ask for notifications again. */
class NotificationAsk(
    private val storage: SecureStorage,
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    /** Not after the system prompt was shown (its answer stands), nor soon after a "Not now". */
    suspend fun mayAsk(): Boolean {
        val postponedAt = storage.getLong(POSTPONED_AT)
        val due = postponedAt == null || nowMillis() - postponedAt >= ASK_AGAIN_AFTER.inWholeMilliseconds
        return due && storage.getBoolean(SYSTEM_ASKED) != true
    }

    suspend fun answered(accepted: Boolean) {
        if (accepted) storage.saveBoolean(SYSTEM_ASKED, true) else storage.saveLong(POSTPONED_AT, nowMillis())
    }

    companion object {
        val ASK_AGAIN_AFTER = 14.days
        private const val SYSTEM_ASKED = "notifications_system_asked"
        private const val POSTPONED_AT = "notifications_postponed_at"
    }
}
