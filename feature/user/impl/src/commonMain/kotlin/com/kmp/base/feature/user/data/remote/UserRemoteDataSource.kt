package com.kmp.base.feature.user.data.remote

import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.feature.user.api.User

class UserRemoteDataSource(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
    private val localStorage: LocalStorage,
    private val appFlavor: AppFlavor
) : BaseRemoteDataSource(networkClient, errorNormalizer) {
    suspend fun getProfile(id: Long): NetworkResult<User> {
        if (appFlavor == AppFlavor.DEMO && id == 1L) {
            return NetworkResult.Success(
                User(
                    id = "1",
                    email = "admin@example.com",
                    name = "Demo Admin",
                    avatar = null,
                    phone = "0123456789"
                )
            )
        }

        return get(
            path = "/v1/cs/customer_users/$id"
        )
    }
}
