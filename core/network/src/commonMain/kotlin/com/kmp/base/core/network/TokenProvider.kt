package com.kmp.base.core.network

/**
 * Unified interface for managing authentication tokens.
 * Handles both retrieval (for Ktor Auth) and storage (from Login/Refresh).
 */
interface TokenProvider {
    suspend fun getAccessToken(): String?

    suspend fun updateAccessToken(newToken: String)

    suspend fun getRefreshToken(): String?

    suspend fun updateRefreshToken(newToken: String)

    suspend fun clearTokens()

    /**
     * Stores the outcome of a token refresh, but only while [usedRefreshToken] (the token the
     * refresh was made with) is still the stored one. False, storing nothing, when the session
     * ended or another user signed in while the refresh was in flight: writing the new tokens
     * then would bring the old session back.
     *
     * [newRefreshToken] is null when the backend does not rotate refresh tokens. Implementations
     * must make the check and the write one atomic step; this default does not.
     */
    suspend fun replaceTokens(
        usedRefreshToken: String,
        newAccessToken: String,
        newRefreshToken: String?,
    ): Boolean {
        if (getRefreshToken() != usedRefreshToken) return false
        newRefreshToken?.let { updateRefreshToken(it) }
        updateAccessToken(newAccessToken)
        return true
    }

    /**
     * Ends the session [usedRefreshToken] belongs to, if it is still the current one. False,
     * clearing nothing, otherwise: a late rejection of an old session must not end the new one.
     */
    suspend fun clearTokensIfCurrent(usedRefreshToken: String): Boolean {
        if (getRefreshToken() != usedRefreshToken) return false
        clearTokens()
        return true
    }

    /**
     * Notifies the application that the current session is unauthenticated
     * (e.g., refresh token expired or account disabled).
     */
    suspend fun notifyUnauthenticated()
}
