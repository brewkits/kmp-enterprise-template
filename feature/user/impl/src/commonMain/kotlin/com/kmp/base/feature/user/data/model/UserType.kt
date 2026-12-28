package com.kmp.base.feature.user.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class UserType(
    val value: String
) {
    CUSTOMER("customer"),
    ADMIN("admin")
}
