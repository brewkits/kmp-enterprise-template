package com.kmp.base.data

import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.transformer.ResponseTransformer
import com.kmp.base.security.AttestationGateway
import kotlinx.serialization.Serializable

@Serializable
data class PushDeviceRequest(
    val token: String,
    val platform: String
)

@Serializable
data class AttestationChallenge(
    val nonce: String
)

@Serializable
data class AttestationRequest(
    val nonce: String,
    val token: String,
    val keyId: String? = null,
    val platform: String
)

@Serializable
data class DeviceAck(
    val accepted: Boolean
)

/** Endpoints describing this device. The backend has to implement them; see CLAUDE.md. */
class DeviceRemoteDataSource(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
    responseTransformer: ResponseTransformer,
    private val platform: String
) : BaseRemoteDataSource(networkClient, errorNormalizer, responseTransformer),
    AttestationGateway {
    suspend fun registerPushToken(token: String): Boolean {
        val result = post<DeviceAck>("/v1/devices", PushDeviceRequest(token, platform))
        return result.isAccepted()
    }

    override suspend fun challenge(): String? {
        val result = get<AttestationChallenge>("/v1/device/attestation/challenge")
        return (result as? NetworkResult.Success)?.data?.nonce
    }

    override suspend fun verify(
        nonce: String,
        token: String,
        keyId: String?
    ): Boolean {
        val request = AttestationRequest(nonce, token, keyId, platform)
        return post<DeviceAck>("/v1/device/attestation", request).isAccepted()
    }

    private fun NetworkResult<DeviceAck>.isAccepted(): Boolean {
        val accepted = (this as? NetworkResult.Success)?.data?.accepted
        return accepted == true
    }
}
