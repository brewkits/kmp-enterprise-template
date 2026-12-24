package com.kmp.base.core.database

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.kmp.base.core.database.entity.UserEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
class DatabaseEncryptionTest {
    private val key = ByteArray(32) { (it * 5 + 1).toByte() }
    private lateinit var dir: String

    @BeforeTest
    fun setUp() {
        dir = NSTemporaryDirectory() + "db-encryption-test-" + NSUUID().UUIDString
        NSFileManager.defaultManager
            .createDirectoryAtPath(dir, withIntermediateDirectories = true, attributes = null, error = null)
    }

    @AfterTest
    fun tearDown() {
        NSFileManager.defaultManager.removeItemAtPath(dir, error = null)
    }

    @Test
    fun theAppDatabaseReportsSqlCipherAndAnUnreadableHeader() =
        runBlocking {
            val factory = IosRoomDatabaseFactory(dir, legacyDirectory = null)
            val db = getAppDatabase(factory, key, isProd = true)
            db.userDao().insertUser(UserEntity("u1", "a@b.c", "Alice", null, null))

            assertNotNull(db.cipherVersion())
            val head = assertNotNull(readFileHead(factory.databaseFilePath(), 16))
            assertEquals(false, isPlaintextSqliteHeader(head))
            db.close()
        }

    @Test
    fun aPlainSqliteDatabaseReportsNoCipherAndThePlaintextMagic() =
        runBlocking {
            val path = "$dir/plain.db"
            val db = Room
                .databaseBuilder<AppDatabase>(name = path)
                .setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
            db.userDao().insertUser(UserEntity("u1", "a@b.c", "Alice", null, null))

            assertNull(db.cipherVersion())
            assertTrue(isPlaintextSqliteHeader(assertNotNull(readFileHead(path, 16))))
            db.close()
        }

    @Test
    fun aMissingFileHasNoHeader() {
        assertNull(readFileHead("$dir/missing.db", 16))
    }
}
