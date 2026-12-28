package com.kmp.base.miniapp.di

import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.miniapp.booking.impl.BookingMiniApp
import org.koin.dsl.module

public val miniAppsImplementationModule: org.koin.core.module.Module = module {
    // Each mini-app module contributes itself; the host collects them with getAll<MiniApp>().
    single<MiniApp>(
        org.koin.core.qualifier
            .named("booking")
    ) { BookingMiniApp() }
}
