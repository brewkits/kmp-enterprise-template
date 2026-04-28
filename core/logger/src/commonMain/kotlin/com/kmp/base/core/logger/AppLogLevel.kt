package com.kmp.base.core.logger

/**
 * Log levels for application logging.
 *
 * - [DEBUG]: Detailed debug information (disabled in Release builds)
 * - [INFO]: Informational messages (disabled in Release builds)
 * - [WARNING]: Warning messages that indicate potential issues
 * - [ERROR]: Error messages with optional stack traces
 */
enum class AppLogLevel {
    DEBUG,
    INFO,
    WARNING,
    ERROR
}
