package com.kmp.base.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "outbox",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["type", "retryCount"]),
        Index(value = ["nextRetryAt"]), // for efficient "due for retry" queries
    ]
)
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val payload: String,
    val createdAt: Long = 0,
    val retryCount: Int = 0,
    val lastError: String? = null,
    /**
     * Epoch ms at which this task may next be retried.
     * 0 = retry immediately. Populated by [OutboxRetryScheduler] with exponential backoff.
     *
     * Query pattern: WHERE nextRetryAt <= currentTimeMs AND retryCount < maxRetries
     */
    val nextRetryAt: Long = 0L,
    /**
     * Conflict resolution strategy applied when the server reports a conflict (409).
     *
     * - LAST_WRITE_WINS: client payload overwrites server state (default, least safe)
     * - SERVER_WINS:     discard client payload, re-fetch server state
     * - CLIENT_WINS:     force-push client payload regardless of server version
     * - MANUAL:          surface conflict to user for manual resolution
     */
    val conflictStrategy: String = ConflictStrategy.LAST_WRITE_WINS.name,
)

enum class ConflictStrategy {
    LAST_WRITE_WINS,
    SERVER_WINS,
    CLIENT_WINS,
    MANUAL,
}
