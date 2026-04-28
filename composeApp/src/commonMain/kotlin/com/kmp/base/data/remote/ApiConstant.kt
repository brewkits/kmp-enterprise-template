package com.kmp.base.data.remote

object ApiConstant {
    val SKIP_AUTH_PATHS = listOf(
        LOGIN
    )
    const val LOGIN = "/v1/auth/login"
    const val USER_PROFILE = "/v1/users/profile"
}
