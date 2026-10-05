package com.kmp.base.core.network.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RefreshTokenRequest(
    @SerialName("refresh_token")
    val refreshToken: String,
    @SerialName("user_type")
    val userType: String = "customer"
)

@Serializable
data class RefreshTokenResponse(
    @SerialName("access_token")
    val accessToken: String,
    /**
     * Present only when the server rotates refresh tokens (OAuth 2.0 Security BCP §4.13
     * recommends rotation for public clients, which every mobile app is).
     *
     * Nullable so a non-rotating backend keeps working unchanged. When the server does start
     * rotating, [NetworkClient] persists this value — without it the client would keep
     * presenting the now-revoked old token, get a 401 on the next refresh, and force-log-out
     * every user at once on a change made entirely server-side.
     */
    @SerialName("refresh_token")
    val refreshToken: String? = null,
    @SerialName("user_type")
    val userType: String? = null
)

@Serializable
data class LoginResponse(
    @SerialName("id")
    val id: Int,
    @SerialName("access_token")
    val accessToken: String,
    @SerialName("refresh_token")
    val refreshToken: String
)
