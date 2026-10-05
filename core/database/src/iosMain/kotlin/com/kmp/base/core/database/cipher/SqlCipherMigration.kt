package com.kmp.base.core.database.cipher

import com.kmp.base.core.database.DatabaseEncryptionMigrationException
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager

/**
 * One-time conversion of the legacy plaintext iOS database to SQLCipher.
 *
 * Before this driver existed, iOS stored the Room database unencrypted. Opening that file with a
 * key fails with "file is not a database", which the recovery path in `getAppDatabase` classifies
 * as corruption and answers by DELETING the database. Upgrading users would lose all local data,
 * so the file is converted here, before Room ever opens it.
 *
 * Crash safety: the plaintext original is only removed after the encrypted copy has been written
 * and re-opened with the key. Each step is recoverable on the next launch:
 * - crash before the swap: the original is untouched; the partial `.encrypting` copy is discarded;
 * - crash mid-swap: the original is restored from `.plaintext-backup` and converted again;
 * - crash after the swap: the leftover backup is deleted.
 * Any failure throws [DatabaseEncryptionMigrationException], which the recovery path never treats
 * as corruption, so a failed conversion can never turn into a wipe.
 */
@OptIn(ExperimentalForeignApi::class)
internal object SqlCipherMigration {
    private const val ENCRYPTING_SUFFIX = ".encrypting"
    private const val BACKUP_SUFFIX = ".plaintext-backup"
    private val SIDECARS = listOf("-wal", "-shm", "-journal")

    private val fileManager get() = NSFileManager.defaultManager

    fun migrateIfPlaintext(
        dbPath: String,
        key: ByteArray
    ) {
        recoverInterruptedSwap(dbPath)
        if (databaseFileState(dbPath) != DatabaseFileState.PLAINTEXT) return

        val encryptedPath = dbPath + ENCRYPTING_SUFFIX
        try {
            deleteWithSidecars(encryptedPath)
            exportEncrypted(dbPath, encryptedPath, key)
            verifyEncrypted(dbPath, encryptedPath, key)
            swap(dbPath, encryptedPath)
        } catch (
            // Any failure must surface as DatabaseEncryptionMigrationException: that type is what
            // keeps the recovery path from treating it as corruption and deleting the database.
            @Suppress("TooGenericExceptionCaught") e: Throwable
        ) {
            deleteWithSidecars(encryptedPath)
            throw e as? DatabaseEncryptionMigrationException
                ?: DatabaseEncryptionMigrationException("Encrypting the legacy iOS database failed; original kept.", e)
        }
    }

    private fun exportEncrypted(
        sourcePath: String,
        encryptedPath: String,
        key: ByteArray
    ) {
        SqlCipherDriver.openConnection(sourcePath).use { plaintext ->
            // Fold the WAL into the main file so the export sees every committed row.
            plaintext.prepare("PRAGMA wal_checkpoint(TRUNCATE)").use { it.step() }
            // sqlcipher_export copies schema and data but not user_version, which Room uses as the
            // schema version: without it Room would treat the database as brand new.
            val userVersion = plaintext.prepare("PRAGMA user_version").use {
                it.step()
                it.getLong(0)
            }

            plaintext.prepare("ATTACH DATABASE ? AS encrypted KEY ?").use {
                it.bindText(1, encryptedPath)
                it.bindText(2, SqlCipherDriver.rawKeyLiteral(key))
                it.step()
            }
            plaintext.prepare("SELECT sqlcipher_export('encrypted')").use { it.step() }
            plaintext.prepare("PRAGMA encrypted.user_version = $userVersion").use { it.step() }
            plaintext.prepare("DETACH DATABASE encrypted").use { it.step() }
        }
    }

    /** Re-open the copy with the key and check it holds the same schema and version. */
    private fun verifyEncrypted(
        sourcePath: String,
        encryptedPath: String,
        key: ByteArray
    ) {
        val expected = SqlCipherDriver.openConnection(sourcePath).use { it.fingerprint() }
        val actual = SqlCipherDriver(key).open(encryptedPath).use { it.fingerprint() }
        if (expected != actual || databaseFileState(encryptedPath) == DatabaseFileState.PLAINTEXT) {
            throw DatabaseEncryptionMigrationException(
                "Encrypted copy does not match the original (expected $expected, got $actual); original kept."
            )
        }
    }

    private fun androidx.sqlite.SQLiteConnection.fingerprint(): String {
        val objects = prepare("SELECT count(*) FROM sqlite_master").use {
            it.step()
            it.getLong(0)
        }
        val version = prepare("PRAGMA user_version").use {
            it.step()
            it.getLong(0)
        }
        return "objects=$objects,user_version=$version"
    }

    private fun swap(
        dbPath: String,
        encryptedPath: String
    ) {
        val backupPath = dbPath + BACKUP_SUFFIX
        deleteWithSidecars(backupPath)
        move(dbPath, backupPath)
        // The WAL was checkpointed with TRUNCATE; the sidecars belong to the plaintext file and
        // would be misread as part of the encrypted one.
        SIDECARS.forEach { delete(dbPath + it) }
        move(encryptedPath, dbPath)
        deleteWithSidecars(backupPath)
    }

    /** Finishes or rolls back a swap interrupted by a crash or kill on a previous launch. */
    private fun recoverInterruptedSwap(dbPath: String) {
        val backupPath = dbPath + BACKUP_SUFFIX
        if (!fileManager.fileExistsAtPath(backupPath)) return
        if (fileManager.fileExistsAtPath(dbPath) && databaseFileState(dbPath) != DatabaseFileState.PLAINTEXT) {
            // The encrypted file is in place; only the cleanup was missed.
            deleteWithSidecars(backupPath)
        } else {
            // Crashed between moving the original away and moving the copy in: put it back.
            delete(dbPath)
            move(backupPath, dbPath)
        }
    }

    private fun move(
        from: String,
        to: String
    ) {
        if (!fileManager.moveItemAtPath(from, toPath = to, error = null)) {
            throw DatabaseEncryptionMigrationException("Could not move $from to $to")
        }
    }

    private fun deleteWithSidecars(path: String) {
        delete(path)
        SIDECARS.forEach { delete(path + it) }
    }

    private fun delete(path: String) {
        if (fileManager.fileExistsAtPath(path)) fileManager.removeItemAtPath(path, error = null)
    }
}
