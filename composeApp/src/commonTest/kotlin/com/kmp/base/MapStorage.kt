package com.kmp.base

import com.kmp.base.core.storage.SecureStorage

/** [SecureStorage] in a map. */
internal class MapStorage : SecureStorage {
    val values = mutableMapOf<String, Any>()

    override suspend fun saveString(
        key: String,
        value: String,
    ) {
        values[key] = value
    }

    override suspend fun getString(key: String) = values[key] as? String

    override suspend fun saveBoolean(
        key: String,
        value: Boolean,
    ) {
        values[key] = value
    }

    override suspend fun getBoolean(key: String) = values[key] as? Boolean

    override suspend fun saveLong(
        key: String,
        value: Long,
    ) {
        values[key] = value
    }

    override suspend fun getLong(key: String) = values[key] as? Long

    override suspend fun remove(key: String) {
        values.remove(key)
    }

    override suspend fun clear() = values.clear()

    override suspend fun exists(key: String) = key in values
}
