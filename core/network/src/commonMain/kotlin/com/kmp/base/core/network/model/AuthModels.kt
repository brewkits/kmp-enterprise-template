package com.kmp.base.core.network.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

@Serializable
data class RefreshTokenRequest(
    @SerialName("refresh_token")
    val refreshToken: String,
    @SerialName("user_type")
    val userType: String = "customer"
)

/** Body of the sign-out call: the token itself says which session to revoke. */
@Serializable
data class RevokeSessionRequest(
    @SerialName("refresh_token")
    val refreshToken: String,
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

/**
 * Reads a refresh response in either shape: the `{"data": {...}}` envelope with camelCase keys
 * that every other endpoint of this template uses, or a flat OAuth-style body with `access_token`.
 */
internal fun parseRefreshResponse(body: String): RefreshTokenResponse {
    val root = Json.parseToJsonElement(body).jsonObject
    val fields = (root["data"] as? JsonObject) ?: root

    fun text(
        camel: String,
        snake: String
    ): String? = ((fields[camel] ?: fields[snake]) as? JsonPrimitive)?.contentOrNull

    return RefreshTokenResponse(
        accessToken = requireNotNull(text("accessToken", "access_token")) { "Refresh response has no access token" },
        refreshToken = text("refreshToken", "refresh_token")
    )
}
