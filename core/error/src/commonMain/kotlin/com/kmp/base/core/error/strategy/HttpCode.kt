package com.kmp.base.core.error.strategy

/** The HTTP statuses the built-in strategies tell apart. */
internal object HttpCode {
    const val BAD_REQUEST = 400
    const val UNAUTHORIZED = 401
    const val PAYMENT_REQUIRED = 402
    const val FORBIDDEN = 403
    const val NOT_FOUND = 404
    const val TIMEOUT = 408
    const val CONFLICT = 409
    const val GONE = 410
    const val UNPROCESSABLE = 422
    const val TOO_MANY_REQUESTS = 429
    const val SERVICE_UNAVAILABLE = 503

    val CLIENT_ERRORS = 400..499
    val SERVER_ERRORS = 500..599

    /** The server, or what stands in front of it, cannot answer right now. */
    val OUTAGE = 500..SERVICE_UNAVAILABLE
}
