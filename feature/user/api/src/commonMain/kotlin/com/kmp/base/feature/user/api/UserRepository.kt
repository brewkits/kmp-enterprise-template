package com.kmp.base.feature.user.api

import kotlinx.coroutines.flow.Flow
import com.kmp.base.core.common.model.DataResult

/**
 * Interface for User data operations.
 * Exposed in the API module for other features to consume.
 */
interface UserRepository {
    /**
     * Fetches the profile for a given user ID and emits it as a Flow of DataResult.
     */
    suspend fun getProfile(id: String): Flow<DataResult<User>>

    /**
     * Returns a Flow of the current authenticated user.
     */
    fun getUserFlow(): Flow<User?>

    /**
     * Clears all user-related data (local DB, cache).
     */
    suspend fun clearUserData()
}
