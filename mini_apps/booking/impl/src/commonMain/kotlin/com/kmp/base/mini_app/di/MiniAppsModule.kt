package com.kmp.base.mini_app.di

import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.mini_app.booking.impl.BookingMiniApp
import org.koin.dsl.module

val miniAppsImplementationModule = module {
    // Register all implemented Mini-Apps here as a contribution to the registry
    single {
        listOf<MiniApp>(
            BookingMiniApp()
        )
    }
}
