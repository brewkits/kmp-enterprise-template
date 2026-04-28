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
    private val remoteDataSource: OtpRemoteDataSource,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BaseRepository(ioDispatcher), OtpRepository {

    override fun verifyOtp(code: String, sessionToken: String): Flow<DataResult<OtpVerifyResult>> =
        requestApi { remoteDataSource.verifyOtp(code, sessionToken) }

    override fun resendOtp(sessionToken: String): Flow<DataResult<Unit>> =
        requestApi { remoteDataSource.resendOtp(sessionToken) }

    override fun sendSmsOtp(phoneNumber: String): Flow<DataResult<Unit>> =
        requestApi { remoteDataSource.sendSmsOtp(phoneNumber) }

    override fun generateTotpSecret(userId: String): Flow<DataResult<TotpEnrollment>> =
        requestApi { remoteDataSource.generateTotpSecret(userId) }

    override fun confirmTotpEnrollment(
        userId: String,
        secret: String,
        code: String,
    ): Flow<DataResult<Unit>> =
        requestApi { remoteDataSource.confirmTotpEnrollment(userId, secret, code) }
}
