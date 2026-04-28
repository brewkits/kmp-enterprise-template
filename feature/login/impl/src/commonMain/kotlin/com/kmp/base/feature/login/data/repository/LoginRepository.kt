package com.kmp.base.feature.login.data.repository

import kotlinx.coroutines.flow.Flow
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.model.LoginResponse

interface LoginRepository {
    suspend fun login(request: LoginRequest): Flow<DataResult<LoginResponse>>
}
