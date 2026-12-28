package com.kmp.base.core.network

import io.ktor.http.HttpStatusCode

internal val CLIENT_ERRORS = 400..499

/** The server is failing, slow or throttling: the same request can work later. */
internal fun HttpStatusCode.isTransient(): Boolean =
    value >= HttpStatusCode.InternalServerError.value ||
        this == HttpStatusCode.RequestTimeout ||
        this == HttpStatusCode.TooManyRequests
