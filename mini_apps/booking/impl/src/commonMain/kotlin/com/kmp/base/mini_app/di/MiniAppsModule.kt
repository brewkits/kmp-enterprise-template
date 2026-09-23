package com.kmp.base.mini_app.di

import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.mini_app.booking.impl.BookingMiniApp
import org.koin.dsl.module

public val miniAppsImplementationModule: org.koin.core.module.Module = module {
    // Register all implemented Mini-Apps here as a contribution to the registry
    single {
        listOf<MiniApp>(
            BookingMiniApp()
        )
    }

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
