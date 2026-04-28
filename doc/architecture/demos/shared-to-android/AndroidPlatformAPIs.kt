package com.kmp.base.demos.shared_to_android

import android.os.Build

/**
 * Purpose: Demo Kotlin calling Android Build and Context APIs.
 */

/**
 * Illustrates how Kotlin shared code accesses Android-specific APIs:
 * 1. Build - System Information.
 * 2. Context - Resources and Services.
 */

class AndroidInfo {
    /**
     * Demo accessing Build configuration info
     */
    fun getDeviceModel(): String {
        return "${Build.MANUFACTURER} ${Build.MODEL}"
    }

    fun getAndroidVersion(): Int {
        return Build.VERSION.SDK_INT
    }
}

/*
class AndroidResourceManager(private val context: Context) {
    fun getString(resId: Int): String {
        return context.getString(resId)
    }
}
*/
