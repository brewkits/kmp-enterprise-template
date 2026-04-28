package com.kmp.base.platform

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * CompositionLocal for providing the current application locale string.
 * This is a PURE provider, no side effects allowed during 'provides'.
 */
val LocalAppLocale = staticCompositionLocalOf { "en" }
