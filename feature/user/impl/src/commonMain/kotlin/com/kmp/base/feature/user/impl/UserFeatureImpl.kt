package com.kmp.base.feature.user.impl

import com.kmp.base.feature.user.api.UserFeatureApi
import com.kmp.base.feature.user.api.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class UserFeatureImpl(
    private val userRepository: UserRepository
) : UserFeatureApi {
    override fun observeCurrentUser(): Flow<UserFeatureApi.UserInfo?> {
        return userRepository.getUserFlow().map { user ->
            user?.let {
                UserFeatureApi.UserInfo(
                    id = it.id,
                    name = it.name,
                    avatarUrl = it.avatar
                )
            }
        }
    }

    override suspend fun clearUserData() {
        userRepository.clearUserData()
    }
}
