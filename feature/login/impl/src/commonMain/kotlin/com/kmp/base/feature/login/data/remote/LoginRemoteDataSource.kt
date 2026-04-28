package com.kmp.base.feature.login.data.remote

import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.model.LoginResponse

class LoginRemoteDataSource(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer
) : BaseRemoteDataSource(networkClient, errorNormalizer) {
    suspend fun login(request: LoginRequest): NetworkResult<LoginResponse> {
        return post<LoginResponse>(
            path = "v1/auth/login",
            body = request
        )
    }
}
