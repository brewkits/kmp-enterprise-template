package com.kmp.base.demos.shared_to_swift

import platform.UIKit.UIDevice
import platform.Foundation.NSUserDefaults
import platform.Foundation.setValue

/**
 * Purpose: Demo Kotlin calling UIDevice and NSUserDefaults directly via CInterop.
 */

class IOSDeviceInfo {
    /**
     * Get device details from UIDevice
     */
    fun getInfo(): String {
        val device = UIDevice.currentDevice
        return "Device: ${device.name}, OS: ${device.systemName} ${device.systemVersion}"
    }
}

class IOSSettings {
    /**
     * Demo storing data in NSUserDefaults
     */
    fun saveTheme(isDark: Boolean) {
        val defaults = NSUserDefaults.standardUserDefaults
        defaults.setBool(isDark, "is_dark_theme")
        println("Kotlin: Saved theme setting to NSUserDefaults")
    }
}
