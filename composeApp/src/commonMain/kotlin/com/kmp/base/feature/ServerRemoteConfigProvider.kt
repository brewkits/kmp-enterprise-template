package com.kmp.base.feature

import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.feature.RemoteConfigProvider
import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.showcase.DemoServerConfig
import com.kmp.base.core.network.transformer.ResponseTransformer

/**
 * Remote config fetched from the app's own backend (`GET /v1/config`) through the same client
 * as every other call: signed, retried, subject to the circuit breaker. The demo build uses it
 * against the demo server; a team without Firebase can use it against their own API. Values
 * arrive as strings and are typed on read; a failed fetch keeps the last good values.
 */
class ServerRemoteConfigProvider(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
    responseTransformer: ResponseTransformer,
) : BaseRemoteDataSource(networkClient, errorNormalizer, responseTransformer),
    RemoteConfigProvider {
    private var values: Map<String, String> = emptyMap()

    override suspend fun refresh(): Boolean {
        val fetched = (get<Map<String, String>>(DemoServerConfig.CONFIG_PATH) as? NetworkResult.Success)?.data
        if (fetched != null) values = fetched
        return fetched != null
    }

    override suspend fun getBoolean(key: String): Boolean? = values[key]?.toBooleanStrictOrNull()

    override suspend fun getString(key: String): String? = values[key]

    override suspend fun getLong(key: String): Long? = values[key]?.toLongOrNull()
}
