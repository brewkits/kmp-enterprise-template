package com.kmp.base.feature.login.domain.usecase

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.util.Secret
import com.kmp.base.core.common.util.ValidateUtil
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.model.LoginResponse
import com.kmp.base.feature.login.data.repository.LoginRepository
import com.kmp.base.feature.user.api.local.setUserId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transform

class LoginUseCase(
    private val loginRepository: LoginRepository,
    private val tokenProvider: TokenProvider,
    private val localStorage: LocalStorage
) {
    suspend operator fun invoke(
        email: String,
        secretPassword: Secret
    ): Flow<DataResult<LoginResponse>> {
        // Validation logic previously mapped in ViewModel, returning domain-specific API errors
        if (email.isBlank() || !ValidateUtil.isValidEmail(email)) {
            return flow { emit(DataResult.Error(ApiError(messageKey = "validation.email.invalid"))) }
        }

        return loginRepository.login(LoginRequest(email, secretPassword)).transform { result ->
            if (result is DataResult.Success) {
                val data = result.data
                try {
                    tokenProvider.updateAccessToken(data.accessToken)
                    tokenProvider.updateRefreshToken(data.refreshToken)
                    localStorage.setUserId(data.id)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (
                    @Suppress("TooGenericExceptionCaught") e: Exception
                ) {
                    // All or nothing: an access token left on disk without its refresh token
                    // would make the next launch look signed in with a session that cannot renew.
                    runCatching { tokenProvider.clearTokens() }
                    throw e
                }
            }
            emit(result)
        }
    }
}
