package com.kmp.base.core.logger

internal actual fun copyStackTrace(
    from: Throwable,
    to: Throwable
) {
    to.stackTrace = from.stackTrace
}
