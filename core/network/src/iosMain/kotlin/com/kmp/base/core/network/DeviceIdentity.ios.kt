package com.kmp.base.core.network

import platform.UIKit.UIDevice

actual fun rawDeviceIdentifier(): String {
    val id = UIDevice.currentDevice.identifierForVendor
    return id?.UUIDString() ?: "unknown-ios-device"
}
