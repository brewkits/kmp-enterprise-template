package com.kmp.base.core.logger

// Kotlin/Native has no settable stack trace; the redacted exception keeps its own.
internal actual fun copyStackTrace(
    from: Throwable,
    to: Throwable
) = Unit
