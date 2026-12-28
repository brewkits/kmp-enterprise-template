package com.kmp.base.feature

import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.feature.RemoteConfigProvider
import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.showcase.DemoServerConfig
import com.kmp.base.core.network.transformer.ResponseTransformer
import com.kmp.base.core.storage.SecureStorage
import kotlinx.serialization.json.Json

/**
 * Remote config fetched from the app's own backend (`GET /v1/config`) through the same client
 * as every other call: signed, retried, subject to the circuit breaker. iOS uses it in every
 * build, Android in the demo (its other builds use Firebase). Values arrive as strings and are
 * typed on read; a failed fetch keeps the last good values.
 *
 * With a [storage], the last good values also survive a restart: a forced update or a paused
 * feature must not come undone because the app was relaunched offline. The request says which
 * [platform] asks, because store build numbers, and so `min_app_version_code`, differ.
 */
class ServerRemoteConfigProvider(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
    responseTransformer: ResponseTransformer,
    private val platform: String = "",
    private val storage: SecureStorage? = null,
) : BaseRemoteDataSource(networkClient, errorNormalizer, responseTransformer),
    RemoteConfigProvider {
    private var values: Map<String, String> = emptyMap()

    private var restored = false

    override suspend fun refresh(): Boolean {
        val params = if (platform.isEmpty()) emptyMap() else mapOf("platform" to platform)
        val result = get<Map<String, String>>(DemoServerConfig.CONFIG_PATH, params)
        val fetched = (result as? NetworkResult.Success)?.data ?: return restore()
        values = fetched
        restored = true
        storage?.saveString(CACHE_KEY, Json.encodeToString(fetched))
        return true
    }

    /** The values of an earlier run, once, if this run has not fetched any. */
    private suspend fun restore(): Boolean {
        val saved = if (restored) null else storage?.getString(CACHE_KEY)
        val decoded = saved?.let { runCatching { Json.decodeFromString<Map<String, String>>(it) }.getOrNull() }
        if (decoded != null) {
            values = decoded
            restored = true
        }
        return decoded != null
    }

    override suspend fun getBoolean(key: String): Boolean? = values[key]?.toBooleanStrictOrNull()

    override suspend fun getString(key: String): String? = values[key]

    override suspend fun getLong(key: String): Long? = values[key]?.toLongOrNull()

    private companion object {
        const val CACHE_KEY = "remote_config.last_good"
    }
}
