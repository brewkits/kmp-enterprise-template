package com.kmp.base.demos.shared_to_android

/**
 * Purpose: Demo setup Koin Dependency Injection for Android platform.
 */

/**
 * Illustrates how to setup Dependency Injection for the Android platform:
 * - Inject services into Shared code.
 * - Provide Android-specific implementations.
 */

/*
val androidModule = module {
    // Inject Android Context
    single { androidContext() }

    // Provide Android-specific repository
    single<IAuthRepository> { AndroidAuthRepository() }
}

fun initKoinAndroid(context: Context) {
    startKoin {
        androidContext(context)
        modules(sharedModule, androidModule)
    }
}
*/
