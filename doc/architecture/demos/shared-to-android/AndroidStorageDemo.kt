package com.kmp.base.demos.shared_to_android

/**
 * Purpose: Demo Kotlin calling SharedPreferences for persistent data storage.
 */

/**
 * Illustrates how Kotlin shared code uses SharedPreferences:
 * Requires Context passed from the Android platform.
 */

/*
class AndroidLocalStorage(private val context: Context) {
    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    fun saveString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    fun getString(key: String): String? {
        return prefs.getString(key, null)
    }
}
*/
