package com.kmp.base.feature.login.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transform
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.repository.BaseRepository
import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.model.LoginResponse
import com.kmp.base.feature.login.data.remote.LoginRemoteDataSource
import com.kmp.base.feature.user.api.local.setUserId
import com.kmp.base.feature.user.api.UserRepository
import com.kmp.base.core.network.TokenProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

class LoginRepositoryImpl(
    private val tokenProvider: TokenProvider,
    private val loginRemoteDataSource: LoginRemoteDataSource,
    private val userRepository: UserRepository,
    private val localStorage: LocalStorage, // Still needed for userId
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : BaseRepository(ioDispatcher), LoginRepository {
    override suspend fun login(request: LoginRequest): Flow<DataResult<LoginResponse>> =
        requestApi {
            loginRemoteDataSource.login(request)
        }.transform { result ->
            if (result is DataResult.Success) {
                val data = result.data
                tokenProvider.updateAccessToken(data.accessToken)
                tokenProvider.updateRefreshToken(data.refreshToken)
                localStorage.setUserId(data.id)

                // DO NOT use .collect { } here as it will block the entire login flow.
                // Profile will be loaded automatically on the Home screen or in the background.
            }
            emit(result)
        }
}
