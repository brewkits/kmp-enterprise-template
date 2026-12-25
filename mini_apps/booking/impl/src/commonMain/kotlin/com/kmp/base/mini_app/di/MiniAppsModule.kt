package com.kmp.base.mini_app.di

import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.mini_app.booking.impl.BookingMiniApp
import org.koin.dsl.module

public val miniAppsImplementationModule: org.koin.core.module.Module = module {
    // Each mini-app module contributes itself; the host collects them with getAll<MiniApp>().
    single<MiniApp>(
        org.koin.core.qualifier
            .named("booking")
    ) { BookingMiniApp() }

    scope(
        org.koin.core.qualifier
            .named("MiniAppScope")
    ) {
        scoped {
            com.kmp.base.mini_app.booking.impl
                .BookingViewModel()
        }
    }
}
