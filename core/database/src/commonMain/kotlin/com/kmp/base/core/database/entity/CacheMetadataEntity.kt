package com.kmp.base.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.datetime.Clock

/**
 * Stores TTL metadata for cache entries managed by [networkBoundResource].
 *
 * Key is a caller-defined string that uniquely identifies the cached resource,
 * e.g. `"markets_list"`, `"user_profile_${userId}"`.
 *
 * The repository checks [isExpired] before deciding whether to fetch from network.
 * On a cache hit that is still fresh, the network call is skipped entirely.
 */
@Entity(tableName = "cache_metadata")
data class CacheMetadataEntity(
    @PrimaryKey val cacheKey: String,
    val cachedAt: Long,
    val ttlMs: Long,
) {
    val isExpired: Boolean
        get() = Clock.System.now().toEpochMilliseconds() - cachedAt > ttlMs
}
