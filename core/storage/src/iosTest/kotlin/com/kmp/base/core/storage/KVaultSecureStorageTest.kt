package com.kmp.base.core.storage

import com.liftric.kvault.KVault
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class KVaultSecureStorageTest {
    /**
     * A test process may or may not be allowed to use the Keychain, and both answers are worth
     * checking: a write either can be read back or throws. It must never fail in silence.
     */
    @Test
    fun aWriteIsReadableOrThrows() =
        runTest {
            val storage = KVaultSecureStorage(KVault("com.kmp.base.test.write", null))

            val text = runCatching { storage.saveString("token", "secret") }
            val flag = runCatching { storage.saveBoolean("flag", true) }
            val time = runCatching { storage.saveLong("time", 1_707_660_000_000) }

            assertEquals(if (text.isSuccess) "secret" else null, storage.getString("token"))
            assertEquals(if (flag.isSuccess) true else null, storage.getBoolean("flag"))
            assertEquals(if (time.isSuccess) 1_707_660_000_000 else null, storage.getLong("time"))
            storage.clear()
        }
}
