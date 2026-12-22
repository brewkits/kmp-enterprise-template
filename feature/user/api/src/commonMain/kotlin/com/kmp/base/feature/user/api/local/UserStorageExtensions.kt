package com.kmp.base.feature.user.api.local

import com.kmp.base.core.storage.LocalStorage

/**
 * Auth token and user identity storage extensions.
 * Placed in user:api so that feature:login can access them without depending on user:impl.
 */

// One source of truth: SessionManager (composeApp) reads the same keys to decide whether a
// session exists, so they must not be spelled twice.
private object UserStorageKeys {
    const val ACCESS_TOKEN = com.kmp.base.core.common.util.StorageKeys.USER_ACCESS_TOKEN
    const val REFRESH_TOKEN = com.kmp.base.core.common.util.StorageKeys.USER_REFRESH_TOKEN
    const val USER_ID = com.kmp.base.core.common.util.StorageKeys.USER_ID
}

suspend fun LocalStorage.setUserAccessToken(token: String) {
    saveString(UserStorageKeys.ACCESS_TOKEN, token)
}

suspend fun LocalStorage.getUserAccessToken(): String? = getString(UserStorageKeys.ACCESS_TOKEN)

suspend fun LocalStorage.setUserRefreshToken(token: String) {
    saveString(UserStorageKeys.REFRESH_TOKEN, token)
}

suspend fun LocalStorage.getUserRefreshToken(): String? = getString(UserStorageKeys.REFRESH_TOKEN)

suspend fun LocalStorage.setUserId(userId: String) {
    saveString(UserStorageKeys.USER_ID, userId)
}

suspend fun LocalStorage.getUserId(): String? = getString(UserStorageKeys.USER_ID)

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
