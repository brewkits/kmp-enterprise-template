package com.kmp.base.feature.user.impl.data.local

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.feature.user.api.User

// Auth token and user ID extensions live in user:api (shared with feature:login).
// Re-export for convenience so existing impl code doesn't need changing.
@Suppress("unused")
val userStorageExtensionsLiveInUserApi = Unit

private object UserStorageKeys {
    const val USER_TYPE = "user_type"
    const val USER_INFO = "user_info"
    const val IS_LOGGED_IN = "is_logged_in"
}

suspend fun LocalStorage.setUserInfo(
    user: User,
    json: Json
) {
    val jsonString = json.encodeToString(user)
    saveString(UserStorageKeys.USER_INFO, jsonString)
}

suspend fun LocalStorage.getUserInfo(json: Json): User? {
    val jsonString = getString(UserStorageKeys.USER_INFO)
    return if (jsonString != null) {
        try {
            json.decodeFromString<User>(jsonString)
        } catch (_: Exception) {
            null
        }
    } else {
        null
    }
}

suspend fun LocalStorage.removeUserInfo() {
    remove(UserStorageKeys.USER_INFO)
}
