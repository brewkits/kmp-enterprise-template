package com.kmp.base.core.common.platform

interface Platform {
    val name: String
    val isAndroid: Boolean
    val isIos: Boolean
}

expect fun getPlatform(): Platform

expect fun getSystemLanguage(): String

expect fun isSystemInDarkTheme(): Boolean
