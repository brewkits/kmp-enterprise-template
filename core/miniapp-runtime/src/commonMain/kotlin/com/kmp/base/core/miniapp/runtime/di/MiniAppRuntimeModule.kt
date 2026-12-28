package com.kmp.base.core.miniapp.runtime.di

import com.kmp.base.core.miniapp.runtime.permission.DenyAllPermissionManager
import com.kmp.base.core.miniapp.api.MiniAppBridge
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import com.kmp.base.core.miniapp.api.PermissionProxy
import com.kmp.base.core.miniapp.runtime.MiniAppBridgeImpl
import com.kmp.base.core.miniapp.runtime.MiniAppManager
import com.kmp.base.core.miniapp.runtime.permission.HostPermissionProxy
import com.kmp.base.core.network.Environment
import org.koin.dsl.module

public val miniAppRuntimeModule = module {
    single { MiniAppRegistry() }
    single<com.kmp.base.core.miniapp.runtime.security.MiniAppSignatureVerifier> {
        com.kmp.base.core.miniapp.runtime.security
            .MiniAppSignatureVerifierImpl(
                flavor = get<Environment>().flavor,
                allowDemoBypass = get<com.kmp.base.core.logger.BuildConfiguration>().isDebug,
                // Base64 DER of your publisher key: startKoin { properties(mapOf("miniapp.publicKey" to …)) }
                publicKeyDerBase64 = getKoin().getProperty<String>("miniapp.publicKey")
            )
    }
    single { MiniAppManager(get(), getKoin(), get()) }
    single<PermissionProxy> { HostPermissionProxy(getOrNull() ?: DenyAllPermissionManager()) }
    single<MiniAppBridge> { MiniAppBridgeImpl(get(), get(), get(), get(), get()) }
}
