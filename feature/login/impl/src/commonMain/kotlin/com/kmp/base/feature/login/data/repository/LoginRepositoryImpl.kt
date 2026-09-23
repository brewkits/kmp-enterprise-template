package com.kmp.base.feature.login.data.repository

import kotlinx.coroutines.flow.Flow
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.repository.BaseRepository
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.model.LoginResponse
import com.kmp.base.feature.login.data.remote.LoginRemoteDataSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

class LoginRepositoryImpl(
    private val loginRemoteDataSource: LoginRemoteDataSource,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : BaseRepository(ioDispatcher),
    LoginRepository {
    override suspend fun login(request: LoginRequest): Flow<DataResult<LoginResponse>> =
        requestApi {
            loginRemoteDataSource.login(request)
        }
}
