package com.kmp.base.core.miniapp.api

import kotlinx.coroutines.flow.Flow

/**
 * Interface that the Host App implements to provide allowed preferences
 * to the Mini-App Sandbox.
 */
interface PublicPreferencesProvider {
    fun getPublicPreferences(): Flow<Map<String, String>>
}
