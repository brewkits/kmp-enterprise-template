package com.kmp.base.core.network

import platform.UIKit.UIDevice

actual fun rawDeviceIdentifier(): String = UIDevice.currentDevice.identifierForVendor?.UUIDString() ?: "unknown-ios-device"
