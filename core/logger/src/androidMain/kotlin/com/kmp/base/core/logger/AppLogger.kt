package com.kmp.base.core.logger

import android.util.Log

actual fun platformLog(
    level: AppLogLevel,
    tag: String,
    message: String,
    throwable: Throwable?
) {
    when (level) {
        AppLogLevel.DEBUG -> {
            Log.d(tag, message)
        }

        AppLogLevel.INFO -> {
            Log.i(tag, message)
        }

        AppLogLevel.WARNING -> {
            if (throwable != null) {
                Log.w(tag, message, throwable)
            } else {
                Log.w(tag, message)
            }
        }

        AppLogLevel.ERROR -> {
            if (throwable != null) {
                Log.e(tag, message, throwable)
            } else {
                Log.e(tag, message)
            }
        }
    }
}
