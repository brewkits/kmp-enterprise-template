package com.kmp.base.feature.user.api

import kotlinx.serialization.Serializable

/**
 * Domain Model for User feature.
 * Decoupled from both Database and Network models.
 */
@Serializable
data class User(
    val id: String,
    val email: String,
    val name: String,
    val avatar: String?,
    val phone: String?
)
