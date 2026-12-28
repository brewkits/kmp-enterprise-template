package com.kmp.base.core.common.platform

import com.kmp.base.core.logger.catching
import com.kmp.base.core.logger.AppLogger
import android.content.Context
import android.content.res.Configuration

class AndroidPlatform : Platform {
    override val name: String = "Android ${android.os.Build.VERSION.SDK_INT}"
    override val isAndroid: Boolean = true
    override val isIos: Boolean = false
}

actual fun getPlatform(): Platform = AndroidPlatform()

actual fun getSystemLanguage(): String =
    java.util.Locale
        .getDefault()
        .language

/**
 * Holds the Application Context for use in `expect fun` top-level functions that cannot
 * receive parameters (e.g. [isSystemInDarkTheme]).
 *
 * **Lifecycle:** Set ONCE in `Application.onCreate()`. Never holds an Activity or View reference.
 * This avoids the DI anti-pattern of calling `GlobalContext.get()` deep inside a function
 * (which crashes if called before Koin initializes and is untestable).
 *
 * Override in tests:
 * ```kotlin
 * AppContextProvider.init(ApplicationProvider.getApplicationContext())
 * ```
 */
object AppContextProvider {
    private var _context: Context? = null

    val context: Context
        get() = _context ?: error(
            "Call AppContextProvider.init(applicationContext) in Application.onCreate() first."
        )

    fun init(context: Context) {
        _context = context.applicationContext // Always applicationContext — never Activity
    }
}

actual fun isSystemInDarkTheme(): Boolean =
    catching {
        val uiMode = AppContextProvider.context.resources.configuration.uiMode
        val nightMode = uiMode and Configuration.UI_MODE_NIGHT_MASK
        nightMode == Configuration.UI_MODE_NIGHT_YES
    }.getOrElse {
        AppLogger.w("Platform", "The night mode is not known; assuming light", it)
        false
    }
