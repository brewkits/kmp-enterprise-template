package com.kmp.base.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig

import io.ktor.client.engine.HttpClientEngine

expect fun createHttpClient(
    environment: Environment,
    engine: HttpClientEngine? = null,
    config: HttpClientConfig<*>.() -> Unit
): HttpClient

expect fun randomUUID(): String
