package com.kmp.base.feature.authotp.data.repository

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.repository.BaseRepository
import com.kmp.base.feature.authotp.api.OtpRepository
import com.kmp.base.feature.authotp.api.OtpVerifyResult
import com.kmp.base.feature.authotp.api.TotpEnrollment
import com.kmp.base.feature.authotp.data.remote.OtpRemoteDataSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow

class OtpRepositoryImpl(
    private val remote: OtpRemoteDataSource,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BaseRepository(ioDispatcher),
    OtpRepository {
    override fun verifyOtp(
        code: String,
        sessionToken: String
    ): Flow<DataResult<OtpVerifyResult>> = requestApi { remote.verifyOtp(code, sessionToken) }

    override fun resendOtp(sessionToken: String): Flow<DataResult<Unit>> = requestApi { remote.resendOtp(sessionToken) }

    override fun sendSmsOtp(phoneNumber: String): Flow<DataResult<Unit>> = requestApi { remote.sendSmsOtp(phoneNumber) }

    override fun generateTotpSecret(userId: String) = requestApi { remote.generateTotpSecret(userId) }

    override fun confirmTotpEnrollment(
        userId: String,
        secret: String,
        code: String,
    ): Flow<DataResult<Unit>> = requestApi { remote.confirmTotpEnrollment(userId, secret, code) }
}
