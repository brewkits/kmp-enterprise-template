package com.kmp.base.core.database.cipher

import androidx.room.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.kmp.base.core.database.AppDatabase
import com.kmp.base.core.database.DatabaseConstants
import com.kmp.base.core.common.security.EncryptionKeyProvider
import com.kmp.base.core.database.DatabaseEncryptionMigrationException
import com.kmp.base.core.database.DatabaseKeyMismatchException
import com.kmp.base.core.database.DatabaseManager
import com.kmp.base.core.database.IosRoomDatabaseFactory
import com.kmp.base.core.database.entity.UserEntity
import com.kmp.base.core.database.getAppDatabase
import com.kmp.base.core.database.isDatabaseCorruptionError
import com.kmp.base.core.database.sqlcipher.SQLITE_DBCONFIG_NO_CKPT_ON_CLOSE
import com.kmp.base.core.database.sqlcipher.kmpsc_sqlite3_db_config
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalForeignApi::class)
class SqlCipherDriverTest {
    private val key = ByteArray(32) { (it * 7 + 3).toByte() }
    private lateinit var dir: String
    private val fm get() = NSFileManager.defaultManager

    @BeforeTest
    fun setUp() {
        dir = NSTemporaryDirectory() + "sqlcipher-test-" + NSUUID().UUIDString
        fm.createDirectoryAtPath(dir, withIntermediateDirectories = true, attributes = null, error = null)
    }

    @AfterTest
    fun tearDown() {
        fm.removeItemAtPath(dir, error = null)
    }

    private fun path(name: String = "test.db") = "$dir/$name"

    private fun isPlaintext(path: String) = databaseFileState(path) == DatabaseFileState.PLAINTEXT

    private fun SQLiteConnection.exec(sql: String) = prepare(sql).use { it.step() }

    private fun SQLiteConnection.long(sql: String) =
        prepare(sql).use {
            it.step()
            it.getLong(0)
        }

    @Test
    fun keyedDatabaseRoundTripsAndIsNotPlaintextOnDisk() {
        SqlCipherDriver(key).open(path()).use { db ->
            db.exec("CREATE TABLE t(id INTEGER PRIMARY KEY, name TEXT)")
            db.prepare("INSERT INTO t(name) VALUES (?)").use {
                it.bindText(1, "secret-value")
                it.step()
            }
        }

        assertFalse(isPlaintext(path()), "header must not be the plaintext SQLite one")
        SqlCipherDriver(key).open(path()).use { db ->
            assertEquals(
                "secret-value",
                db.prepare("SELECT name FROM t").use {
                    it.step()
                    it.getText(0)
                }
            )
            val version = db.prepare("PRAGMA cipher_version").use {
                it.step()
                it.getText(0)
            }
            assertTrue(version.startsWith("4."), "unexpected cipher_version $version")
        }
    }

    @Test
    fun plaintextDatabaseWithUncheckpointedWalIsMigratedWithoutDataLoss() {
        // Recreate a legacy database whose latest commits are still only in the WAL — the state an
        // app killed by iOS leaves behind.
        SqlCipherDriver.openConnection(path()).use { db ->
            kmpsc_sqlite3_db_config(db.dbPointer, SQLITE_DBCONFIG_NO_CKPT_ON_CLOSE, 1, null)
            db.exec("PRAGMA journal_mode=WAL")
            db.exec("PRAGMA wal_autocheckpoint=0")
            db.exec("CREATE TABLE t(id INTEGER PRIMARY KEY, name TEXT)")
            repeat(50) { i ->
                db.prepare("INSERT INTO t(name) VALUES (?)").use {
                    it.bindText(1, "row$i")
                    it.step()
                }
            }
            db.exec("PRAGMA user_version = 4")
        }
        assertTrue(fm.fileExistsAtPath(path() + "-wal"), "test setup: WAL should still hold the commits")
        assertTrue(isPlaintext(path()))

        SqlCipherMigration.migrateIfPlaintext(path(), key)

        assertFalse(isPlaintext(path()))
        SqlCipherDriver(key).open(path()).use { db ->
            assertEquals(50, db.long("SELECT count(*) FROM t"))
            assertEquals(4, db.long("PRAGMA user_version"), "user_version is Room's schema version and must survive")
        }
        listOf(".encrypting", ".plaintext-backup").forEach {
            assertFalse(fm.fileExistsAtPath(path() + it), "leftover $it")
        }
    }

    @Test
    fun migrationIsANoOpForMissingOrAlreadyEncryptedFiles() {
        SqlCipherMigration.migrateIfPlaintext(path(), key)
        assertFalse(fm.fileExistsAtPath(path()))

        SqlCipherDriver(key).open(path()).use { it.exec("CREATE TABLE t(x)") }
        SqlCipherMigration.migrateIfPlaintext(path(), key)
        SqlCipherDriver(key).open(path()).use { assertEquals(0, it.long("SELECT count(*) FROM t")) }
    }

    @Test
    fun crashBetweenMovesIsRolledBackAndMigratedOnNextLaunch() {
        SqlCipherDriver.openConnection(path()).use { db ->
            db.exec("CREATE TABLE t(x)")
            db.exec("INSERT INTO t VALUES (42)")
        }
        // Simulate a kill right after the original was moved aside.
        fm.moveItemAtPath(path(), toPath = path() + ".plaintext-backup", error = null)

        SqlCipherMigration.migrateIfPlaintext(path(), key)

        SqlCipherDriver(key).open(path()).use { assertEquals(42, it.long("SELECT x FROM t")) }
        assertFalse(fm.fileExistsAtPath(path() + ".plaintext-backup"))
    }

    @Test
    fun failedMigrationIsNeverClassifiedAsCorruption() {
        val e = DatabaseEncryptionMigrationException("x", RuntimeException("file is not a database (SQLITE_NOTADB)"))
        assertFalse(isDatabaseCorruptionError(e))
        assertFalse(isDatabaseCorruptionError(RuntimeException("wrapped", e)))
    }

    @Test
    fun roomDataWrittenByAPreEncryptionBuildSurvivesTheUpgrade() =
        runBlocking {
            val dbPath = "$dir/${DatabaseConstants.DATABASE_NAME}"
            // A plaintext database, as an app that did not encrypt it would have created: Room +
            // plain SQLite.
            val legacy = Room
                .databaseBuilder<AppDatabase>(name = dbPath)
                .setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
            legacy.userDao().insertUser(UserEntity("u1", "a@b.c", "Alice", null, null))
            legacy.close()
            assertTrue(isPlaintext(dbPath))

            val upgraded = getAppDatabase(IosRoomDatabaseFactory(dir, legacyDirectory = null), key, isProd = true)
            assertEquals("Alice", upgraded.userDao().getUserById("u1")?.name)
            upgraded.close()

            assertFalse(isPlaintext(dbPath), "database must be encrypted after upgrade")
        }

    @Test
    fun databaseRestoredOntoANewDeviceIsRecreatedInsteadOfBrickingTheApp() =
        runBlocking {
            // Device A wrote an encrypted database; the backup restores the file but not the
            // device-only Keychain key, so the new device has a different key.
            getAppDatabase(IosRoomDatabaseFactory(dir, legacyDirectory = null), key, isProd = true).apply {
                userDao().insertUser(UserEntity("u1", "a@b.c", "Alice", null, null))
                close()
            }
            val newDeviceKey = ByteArray(32) { 9 }

            // DatabaseManager parents a never-completing SupervisorJob on appScope, so it needs its
            // own scope; runBlocking's would wait for that job forever.
            val appScope = CoroutineScope(Dispatchers.Default)
            val manager = DatabaseManager(
                factory = IosRoomDatabaseFactory(dir, legacyDirectory = null),
                keyProvider = FixedKeyProvider(newDeviceKey),
                appScope = appScope,
                isProd = true
            )
            val db = manager.getDatabase()

            assertNull(db.userDao().getUserById("u1"), "undecryptable data is gone")
            db.userDao().insertUser(UserEntity("u2", "b@c.d", "Bob", null, null))
            assertEquals("Bob", db.userDao().getUserById("u2")?.name, "and the app works again")
            db.close()
            appScope.cancel()
        }

    @Test
    fun plaintextFileOpenedWithoutMigrationIsNeverDeleted() {
        SqlCipherDriver.openConnection(path()).use { db ->
            db.exec("CREATE TABLE t(x)")
            db.exec("INSERT INTO t VALUES (7)")
        }

        val e = assertFailsWith<DatabaseEncryptionMigrationException> { SqlCipherDriver(key).open(path()) }
        assertFalse(isDatabaseCorruptionError(e))
        SqlCipherDriver.openConnection(path()).use { assertEquals(7, it.long("SELECT x FROM t")) }
    }

    @Test
    fun wrongKeyOnEncryptedFileIsReportedAsKeyMismatch() {
        SqlCipherDriver(key).open(path()).use { it.exec("CREATE TABLE t(x)") }

        val e = assertFailsWith<DatabaseKeyMismatchException> { SqlCipherDriver(ByteArray(32) { 1 }).open(path()) }
        assertTrue(isDatabaseCorruptionError(e))
    }

    @Test
    fun legacyDocumentsDatabaseIsMovedOutOfBackupWithItsData() =
        runBlocking {
            val legacyDir = "$dir/Documents"
            val newDir = "$dir/AppSupport/Database"
            fm.createDirectoryAtPath(legacyDir, withIntermediateDirectories = true, attributes = null, error = null)
            val legacyPath = "$legacyDir/${DatabaseConstants.DATABASE_NAME}"
            // A pre-encryption install: plaintext Room database in Documents.
            Room
                .databaseBuilder<AppDatabase>(name = legacyPath)
                .setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
                .apply {
                    userDao().insertUser(UserEntity("u1", "a@b.c", "Alice", null, null))
                    close()
                }

            val db = getAppDatabase(IosRoomDatabaseFactory(newDir, legacyDir), key, isProd = true)
            assertEquals("Alice", db.userDao().getUserById("u1")?.name)
            db.close()

            assertFalse(fm.fileExistsAtPath(legacyPath), "legacy file must be gone")
            listOf("-wal", "-shm").forEach { assertFalse(fm.fileExistsAtPath(legacyPath + it)) }
            assertFalse(isPlaintext("$newDir/${DatabaseConstants.DATABASE_NAME}"))
            assertTrue(isExcludedFromBackup(newDir), "database directory must be excluded from backup")
        }

    @Test
    fun relocationNeverOverwritesAnExistingDatabase() {
        val legacyDir = "$dir/Documents"
        val newDir = "$dir/Database"
        fm.createDirectoryAtPath(legacyDir, withIntermediateDirectories = true, attributes = null, error = null)
        fm.createDirectoryAtPath(newDir, withIntermediateDirectories = true, attributes = null, error = null)
        val legacyPath = "$legacyDir/${DatabaseConstants.DATABASE_NAME}"
        val newPath = "$newDir/${DatabaseConstants.DATABASE_NAME}"
        SqlCipherDriver.openConnection(legacyPath).use { it.exec("CREATE TABLE old(x)") }
        SqlCipherDriver(key).open(newPath).use { it.exec("CREATE TABLE current(x)") }

        DatabaseLocation.relocate(legacyPath, newPath, key)

        assertTrue(fm.fileExistsAtPath(legacyPath), "ambiguous legacy file is left untouched")
        SqlCipherDriver(key).open(newPath).use {
            assertEquals(1, it.long("SELECT count(*) FROM sqlite_master WHERE name = 'current'"))
        }
    }

    private fun isExcludedFromBackup(path: String): Boolean =
        memScoped {
            val value = alloc<ObjCObjectVar<Any?>>()
            NSURL.fileURLWithPath(path).getResourceValue(value.ptr, forKey = NSURLIsExcludedFromBackupKey, error = null)
            (value.value as? NSNumber)?.boolValue == true
        }

    private class FixedKeyProvider(
        private val key: ByteArray
    ) : EncryptionKeyProvider {
        override suspend fun getDatabaseKey() = key

        override suspend fun getFieldEncryptionKey() = key
    }
}
