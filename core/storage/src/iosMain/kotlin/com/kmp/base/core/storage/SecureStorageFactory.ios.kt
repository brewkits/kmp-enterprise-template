package com.kmp.base.core.storage

import com.liftric.kvault.KVault

private const val KEYCHAIN_SERVICE = "com.kmp.base.secure_store"
private const val KEYCHAIN_ACCESS_GROUP = ""

internal actual fun createPlatformKVault(context: Any?): KVault {
    return KVault(
        serviceName = KEYCHAIN_SERVICE,
        accessGroup = KEYCHAIN_ACCESS_GROUP.ifEmpty { null }
    )
}
