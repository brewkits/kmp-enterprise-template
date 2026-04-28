package com.kmp.base.feature.login.data.model

import kotlinx.serialization.Serializable

@Serializable
data class LoginResponse(
    val id: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long? = null
)
