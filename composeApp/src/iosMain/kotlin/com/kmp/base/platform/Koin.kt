package com.kmp.base.platform

import com.kmp.base.di.initKoin
import com.kmp.base.di.iosModule

/**
 * Initialize Koin for iOS
 * Called from Swift/Obj-C code
 */
fun doInitKoin() {
    initKoin(additionalModules = listOf(iosModule))
}
