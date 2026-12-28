package com.kmp.base.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kmp.base.core.database.entity.CacheMetadataEntity

import kotlin.time.Clock

@Dao
interface CacheMetadataDao {
    @Query("SELECT * FROM cache_metadata WHERE cacheKey = :key LIMIT 1")
    suspend fun get(key: String): CacheMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(metadata: CacheMetadataEntity)

    @Query("DELETE FROM cache_metadata")
    suspend fun deleteAll()

    @Query("DELETE FROM cache_metadata WHERE cacheKey = :key")
    suspend fun invalidate(key: String)

    @Query("DELETE FROM cache_metadata WHERE cachedAt + ttlMs < :nowMs")
    suspend fun evictExpired(nowMs: Long = Clock.System.now().toEpochMilliseconds())
}
