package com.kmp.base.feature.user.api.local

import com.kmp.base.core.storage.LocalStorage

/**
 * Auth token and user identity storage extensions.
 * Placed in user:api so that feature:login can access them without depending on user:impl.
 */

private object UserStorageKeys {
    const val ACCESS_TOKEN = "access_token"
    const val REFRESH_TOKEN = "refresh_token"
    const val USER_ID = "user_id"
}

suspend fun LocalStorage.setUserAccessToken(token: String) {
    saveString(UserStorageKeys.ACCESS_TOKEN, token)
}

suspend fun LocalStorage.getUserAccessToken(): String? {
    return getString(UserStorageKeys.ACCESS_TOKEN)
}

suspend fun LocalStorage.setUserRefreshToken(token: String) {
    saveString(UserStorageKeys.REFRESH_TOKEN, token)
}

suspend fun LocalStorage.getUserRefreshToken(): String? {
    return getString(UserStorageKeys.REFRESH_TOKEN)
}

suspend fun LocalStorage.setUserId(userId: String) {
    saveString(UserStorageKeys.USER_ID, userId)
}

suspend fun LocalStorage.getUserId(): String? {
    return getString(UserStorageKeys.USER_ID)
}

suspend fun LocalStorage.removeUserAccessToken() {
    remove(UserStorageKeys.ACCESS_TOKEN)
}

suspend fun LocalStorage.removeUserRefreshToken() {
    remove(UserStorageKeys.REFRESH_TOKEN)
}

suspend fun LocalStorage.removeUserId() {
    remove(UserStorageKeys.USER_ID)
}

/**
 * Removes all user authentication data from storage.
 *
 * IMPORTANT: Does NOT call [clear] — that would wipe ALL KVault entries including
 * the database encryption key, making the encrypted database permanently inaccessible.
 * Only removes the specific keys owned by the user auth scope.
 */
suspend fun LocalStorage.clearUserAuthData() {
    removeUserAccessToken()
    removeUserRefreshToken()
    removeUserId()
}
