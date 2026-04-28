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
     * Notifies the application that the current session is unauthenticated
     * (e.g., refresh token expired or account disabled).
     */
    suspend fun notifyUnauthenticated()
}
