package com.kmp.base.core.common.platform

import platform.Foundation.currentLocale
import platform.Foundation.languageCode
import platform.UIKit.UITraitCollection
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.currentTraitCollection
import platform.UIKit.UIDevice

class IOSPlatform : Platform {
    override val name: String = UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion
    override val isAndroid: Boolean = false
    override val isIos: Boolean = true
}

actual fun getPlatform(): Platform = IOSPlatform()

actual fun getSystemLanguage(): String = platform.Foundation.NSLocale.currentLocale.languageCode

actual fun isSystemInDarkTheme(): Boolean {
    val style = UITraitCollection.currentTraitCollection.userInterfaceStyle
    return style == UIUserInterfaceStyle.UIUserInterfaceStyleDark
}
