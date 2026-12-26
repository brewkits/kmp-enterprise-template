package com.kmp.base.feature

import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.google.firebase.remoteconfig.remoteConfig
import com.kmp.base.core.feature.RemoteConfigProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Firebase Remote Config implementation of [RemoteConfigProvider].
 *
 * Reads boolean/string/long flag values from Firebase Remote Config.
 * Falls back to cached values when offline. The cache TTL is 1 hour in production;
 * set to 0 for debug builds to always fetch fresh values.
 *
 * Bound in [androidModule] for every build but the demo (which reads its own backend).
 * Requires a valid `google-services.json` in `composeApp/`.
 */
class FirebaseRemoteConfigProvider : RemoteConfigProvider {
    companion object {
        private const val DEFAULT_MIN_FETCH_INTERVAL_SEC = 3600L
    }

    private val remoteConfig: FirebaseRemoteConfig = Firebase.remoteConfig

    init {
        remoteConfig.setConfigSettingsAsync(
            FirebaseRemoteConfigSettings
                .Builder()
                .setMinimumFetchIntervalInSeconds(DEFAULT_MIN_FETCH_INTERVAL_SEC)
                .build()
        )
    }

    override suspend fun refresh(): Boolean =
        suspendCancellableCoroutine { cont ->
            remoteConfig
                .fetchAndActivate()
                .addOnSuccessListener { cont.resume(true) }
                .addOnFailureListener { cont.resume(false) }
        }

    override suspend fun getBoolean(key: String): Boolean? {
        val value = remoteConfig.getValue(key)
        return if (value.source != FirebaseRemoteConfig.VALUE_SOURCE_STATIC) value.asBoolean() else null
    }

    override suspend fun getString(key: String): String? {
        val value = remoteConfig.getValue(key)
        return if (value.source != FirebaseRemoteConfig.VALUE_SOURCE_STATIC) value.asString() else null
    }

    override suspend fun getLong(key: String): Long? {
        val value = remoteConfig.getValue(key)
        return if (value.source != FirebaseRemoteConfig.VALUE_SOURCE_STATIC) value.asLong() else null
    }
}
