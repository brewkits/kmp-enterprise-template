package com.kmp.base.demos.android_to_shared

/**
 * Purpose: Android implementation of IAuthRepository.
 * Illustrates how Shared code calls Android platform APIs.
 */

interface IAuthRepository {
    suspend fun login(
        user: String,
        pass: String
    ): Boolean
}

/**
 * 🎯 PROBLEM: IAuthRepository is an interface in commonMain.
 *            - It is injected into the Shared ViewModel via Koin.
 *            - Shared code only knows the Interface, not the implementation.
 */
class AndroidAuthRepository : IAuthRepository {
    override suspend fun login(
        user: String,
        pass: String
    ): Boolean {
        println("Android: Performing login via OkHttp or Firebase...")
        // Real implementation here
        return true
    }
}
