package com.kmp.base.core.database

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSURL
import kotlinx.cinterop.ObjCObjectVar

class IosRoomDatabaseFactory : RoomDatabaseFactory {
    @OptIn(ExperimentalForeignApi::class)
    override fun createBuilder(
        encryptionKey: ByteArray,
        isProd: Boolean
    ): RoomDatabase.Builder<AppDatabase> {
        val dbFilePath = NSHomeDirectory() + "/Documents/" + DatabaseConstants.DATABASE_NAME

        // Apply NSFileProtectionComplete to the database file.
        applyFileProtectionToDbFile(dbFilePath)

        return Room.databaseBuilder<AppDatabase>(
            name = dbFilePath
        )
            .addMigrations(*AppMigrations.ALL)
            .apply {
                // Safety: Never destructively migrate in Production.
                if (!isProd) {
                    fallbackToDestructiveMigration(dropAllTables = true)
                }
            }
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun setFileProtection(
        fileUrl: NSURL,
        pathForLog: String
    ) {
        memScoped {
            val errorPtr = alloc<ObjCObjectVar<NSError?>>()
            val success = fileUrl.setResourceValue(
                NSFileProtectionCompleteUntilFirstUserAuthentication,
                forKey = NSFileProtectionKey,
                error = errorPtr.ptr
            )
            if (!success) {
                val msg = errorPtr.value?.localizedDescription ?: "unknown error"
                println(
                    "[IosRoomDatabaseFactory] E: Failed to apply NSFileProtectionCompleteUntilFirstUserAuthentication to $pathForLog: $msg"
                )
            }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun deleteDatabase() {
        val dbFilePath = NSHomeDirectory() + "/Documents/" + DatabaseConstants.DATABASE_NAME
        val fileManager = NSFileManager.defaultManager
        for (suffix in listOf("", "-wal", "-shm", "-journal")) {
            val path = dbFilePath + suffix
            if (fileManager.fileExistsAtPath(path)) {
                memScoped {
                    val errorPtr = alloc<ObjCObjectVar<NSError?>>()
                    val deleted = fileManager.removeItemAtPath(path, error = errorPtr.ptr)
                    if (!deleted) {
                        println("[IosRoomDatabaseFactory] W: Failed to delete DB file $suffix: ${errorPtr.value?.localizedDescription}")
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun applyFileProtectionToDbFile(filePath: String) {
        val fileManager = NSFileManager.defaultManager

        // 🔐 SECURITY BEST PRACTICE: Apply protection to the parent directory
        // so that dynamically created sidecar files (-wal, -shm) automatically inherit it.
        val parentPath = filePath.substringBeforeLast('/')
        val parentUrl = NSURL.fileURLWithPath(parentPath)
        setFileProtection(parentUrl, parentPath)

        // Pre-create the file with the correct protection class so Room inherits it.
        // 🔐 SECURITY TRADE-OFF:
        // NSFileProtectionCompleteUntilFirstUserAuthentication (not NSFileProtectionComplete)
        // is intentional here. NSFileProtectionComplete locks the file when the device is locked,
        // which would crash Room during background Silent Push sync.
        // This class provides strong protection (file encrypted at rest) while still allowing
        // background access after the user has unlocked the device at least once after boot.
        if (!fileManager.fileExistsAtPath(filePath)) {
            fileManager.createFileAtPath(
                path = filePath,
                contents = null,
                attributes = mapOf(NSFileProtectionKey to NSFileProtectionCompleteUntilFirstUserAuthentication)
            )
        } else {
            // File already exists (app restart) — re-apply the protection class.
            // FIX: passing error = null silently swallowed failures. Use memScoped to
            // capture the NSError and log it so protection failures are observable.
            setFileProtection(NSURL.fileURLWithPath(filePath), filePath)
        }

        // Also protect the associated WAL and SHM sidecar files that SQLite creates.
        for (suffix in listOf("-wal", "-shm")) {
            val sidecarPath = filePath + suffix
            if (fileManager.fileExistsAtPath(sidecarPath)) {
                setFileProtection(NSURL.fileURLWithPath(sidecarPath), sidecarPath)
            }
        }
    }
}
