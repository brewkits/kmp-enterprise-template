package com.kmp.base.core.logger

import platform.Foundation.NSLog

/**
 * Controls whether to use NSLog (slower, persistent) or println (faster, ephemeral).
 *
 * - NSLog: Logs persist in system logs, accessible via Console.app. Slower (~10x).
 * - println: Logs only to Xcode console, not persistent. Faster.
 *
 * Default: false (use println for better performance)
 * Set to true if you need persistent logs accessible after app closes.
 */
var useNSLog: Boolean = false

actual fun platformLog(
    level: AppLogLevel,
    tag: String,
    message: String,
    throwable: Throwable?
) {
    val formattedMessage = when (level) {
        AppLogLevel.DEBUG -> {
            "DEBUG [$tag]: $message"
        }

        AppLogLevel.INFO -> {
            "INFO [$tag]: $message"
        }

        AppLogLevel.WARNING -> {
            if (throwable != null) {
                val className = throwable::class.simpleName ?: "Exception"
                val errorMessage = throwable.message ?: "No message"
                "WARNING [$tag]: $message | $errorMessage ($className)"
            } else {
                "WARNING [$tag]: $message"
            }
        }

        AppLogLevel.ERROR -> {
            if (throwable != null) {
                val className = throwable::class.simpleName ?: "Exception"
                val errorMessage = throwable.message ?: "No message"
                "ERROR [$tag]: $message | $errorMessage ($className)\n${throwable.stackTraceToString()}"
            } else {
                "ERROR [$tag]: $message"
            }
        }
    }

    // Use println for better performance (default)
    // Switch to NSLog if persistent logging is needed
    if (useNSLog) {
        NSLog(formattedMessage.replace("%", "%%"))
    } else {
        println(formattedMessage)
    }
}
