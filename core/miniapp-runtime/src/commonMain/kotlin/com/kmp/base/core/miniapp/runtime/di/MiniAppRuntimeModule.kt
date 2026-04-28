package com.kmp.base.core.miniapp.runtime.di

import com.kmp.base.core.miniapp.api.MiniAppBridge
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import com.kmp.base.core.miniapp.api.PermissionProxy
import com.kmp.base.core.miniapp.runtime.MiniAppBridgeImpl
import com.kmp.base.core.miniapp.runtime.MiniAppManager
import com.kmp.base.core.miniapp.runtime.permission.HostPermissionProxy
import org.koin.dsl.module

public val miniAppRuntimeModule = module {
    single { MiniAppRegistry() }
    single { MiniAppManager(get(), getKoin()) }
    single<PermissionProxy> { HostPermissionProxy(get()) }
    single<MiniAppBridge> { MiniAppBridgeImpl(get(), get(), get(), get(), get()) }
}
