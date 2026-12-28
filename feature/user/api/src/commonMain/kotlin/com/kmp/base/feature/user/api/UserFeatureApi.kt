package com.kmp.base.feature.user.api

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * API Contract for the User Feature.
 * Other modules (e.g., Login, Chat, Settings) depend ONLY on this module, NOT the implementation.
 * This guarantees zero circular dependencies and lightning-fast compilation.
 */
interface UserFeatureApi {
    /**
     * Public Route accessible by other modules.
     * e.g., Navigator.navigateTo(UserFeatureApi.Route.Profile(id = "123"))
     */
    @Serializable
    data class ProfileRoute(
        val userId: String
    )

    /**
     * Shared Domain Model.
     * Kept minimal to avoid exposing implementation details.
     */
    data class UserInfo(
        val id: String,
        val name: String,
        val avatarUrl: String?
    )

    /**
     * Shared UseCase or Service exposed to other modules.
     */
    fun observeCurrentUser(): Flow<UserInfo?>

    suspend fun clearUserData()
}
