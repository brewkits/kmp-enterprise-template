package com.kmp.base.feature.authotp.data.remote

import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.feature.authotp.api.OtpVerifyResult
import com.kmp.base.feature.authotp.api.TotpEnrollment
import kotlinx.serialization.Serializable

class OtpRemoteDataSource(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
) : BaseRemoteDataSource(networkClient, errorNormalizer) {
    suspend fun sendSmsOtp(phoneNumber: String): NetworkResult<Unit> {
        val body = SendSmsRequest(phoneNumber)
        return post(path = "v1/auth/otp/sms/send", body = body)
    }

    suspend fun verifyOtp(
        code: String,
        sessionToken: String
    ): NetworkResult<OtpVerifyResult> {
        val body = VerifyOtpRequest(code, sessionToken)
        return post(path = "v1/auth/otp/verify", body = body)
    }

    suspend fun resendOtp(sessionToken: String): NetworkResult<Unit> {
        val body = ResendOtpRequest(sessionToken)
        return post(path = "v1/auth/otp/resend", body = body)
    }

    suspend fun generateTotpSecret(userId: String): NetworkResult<TotpEnrollment> {
        val body = TotpGenerateRequest(userId)
        return post(path = "v1/auth/totp/generate", body = body)
    }

    suspend fun confirmTotpEnrollment(
        userId: String,
        secret: String,
        code: String,
    ): NetworkResult<Unit> {
        val body = TotpConfirmRequest(userId, secret, code)
        return post(path = "v1/auth/totp/confirm", body = body)
    }

    @Serializable private data class SendSmsRequest(
        val phoneNumber: String
    )

    @Serializable private data class VerifyOtpRequest(
        val code: String,
        val sessionToken: String
    )

    @Serializable private data class ResendOtpRequest(
        val sessionToken: String
    )

    @Serializable private data class TotpGenerateRequest(
        val userId: String
    )

    @Serializable private data class TotpConfirmRequest(
        val userId: String,
        val secret: String,
        val code: String,
    )
}
