package com.kmp.base.feature.login.data.model

import kotlinx.serialization.Serializable
import com.kmp.base.core.common.util.Secret

@Serializable
data class LoginRequest(
    val email: String,
    val password: Secret // Secret keeps it out of logs and toString()
)
