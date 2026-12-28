package com.kmp.base.core.database.cipher

import com.kmp.base.core.database.DatabaseEncryptionMigrationException
import com.kmp.base.core.database.DatabaseKeyMismatchException
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.numberWithBool

/**
 * Where the iOS database lives, and the one-time move out of `Documents/`.
 *
 * The database is encrypted with a Keychain key that is `ThisDeviceOnly`, so it is never in a
 * backup. Backing the file up anyway only produces an undecryptable copy on a new device (which
 * the app then has to discard) and puts the user's encrypted data in iCloud for nothing. The
 * directory is therefore excluded from backup. The flag is set on the directory, not the file:
 * SQLite deletes and recreates the -wal/-shm sidecars, which would drop a per-file flag.
 *
 * `Library/Application Support` rather than `Documents/` because Documents is user-visible
 * through the Files app when file sharing is enabled.
 */
@OptIn(ExperimentalForeignApi::class)
internal object DatabaseLocation {
    private val SIDECARS = listOf("-wal", "-shm", "-journal", ".lck")

    val defaultDirectory: String get() = NSHomeDirectory() + "/Library/Application Support/Database"

    /** Where builds before this change kept the database. */
    val legacyDirectory: String get() = NSHomeDirectory() + "/Documents"

    private val fileManager get() = NSFileManager.defaultManager

    /** Creates [directory] if needed and (re)applies the exclude-from-backup flag. */
    fun prepare(directory: String) {
        if (!fileManager.fileExistsAtPath(directory)) {
            val created = fileManager.createDirectoryAtPath(
                directory,
                withIntermediateDirectories = true,
                attributes = null,
                error = null
            )
            if (!created) throw DatabaseEncryptionMigrationException("Could not create $directory")
        }
        NSURL.fileURLWithPath(directory).setResourceValue(
            NSNumber.numberWithBool(true),
            forKey = NSURLIsExcludedFromBackupKey,
            error = null
        )
    }

    /**
     * Moves a database left in [legacyPath] to [targetPath]. The WAL is checkpointed first so the
     * main file holds every committed row, then the main file is moved with a single rename (same
     * volume, so atomic): a crash leaves the database either fully in the old place or fully in
     * the new one. Failures throw [DatabaseEncryptionMigrationException], which never leads to a
     * delete, and the move is retried on the next launch.
     */
    fun relocate(
        legacyPath: String,
        targetPath: String,
        key: ByteArray
    ) {
        val legacyState = databaseFileState(legacyPath)
        if (legacyState == DatabaseFileState.MISSING) {
            // Only empty sidecars can be left behind (by a crash right after the move).
            if (fileManager.fileExistsAtPath(targetPath)) SIDECARS.forEach { delete(legacyPath + it) }
            return
        }
        if (fileManager.fileExistsAtPath(targetPath)) {
            // Both exist: never overwrite either. The current database wins; the old file is
            // left in place untouched rather than guessed about.
            return
        }
        when (legacyState) {
            DatabaseFileState.PLAINTEXT -> checkpoint { SqlCipherDriver.openConnection(legacyPath) }

            DatabaseFileState.ENCRYPTED -> checkpointEncrypted(legacyPath, key)

            DatabaseFileState.UNREADABLE -> throw DatabaseEncryptionMigrationException(
                "Legacy database at $legacyPath is unreadable (device locked?); will retry."
            )

            else -> Unit
        }
        if (!fileManager.moveItemAtPath(legacyPath, toPath = targetPath, error = null)) {
            throw DatabaseEncryptionMigrationException("Could not move $legacyPath to $targetPath")
        }
        SIDECARS.forEach { delete(legacyPath + it) }
    }

    private fun checkpointEncrypted(
        path: String,
        key: ByteArray
    ) {
        try {
            checkpoint { SqlCipherDriver(key).open(path) }
        } catch (_: DatabaseKeyMismatchException) {
            // Written under another device's key: undecryptable anyway. Move it as-is and let the
            // normal recovery path recreate it.
        }
    }

    private inline fun checkpoint(open: () -> androidx.sqlite.SQLiteConnection) {
        open().use { it.prepare("PRAGMA wal_checkpoint(TRUNCATE)").use { statement -> statement.step() } }
    }

    private fun delete(path: String) {
        if (fileManager.fileExistsAtPath(path)) fileManager.removeItemAtPath(path, error = null)
    }
}
