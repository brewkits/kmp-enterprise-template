package com.kmp.base.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import net.zetetic.database.sqlcipher.SQLiteDatabaseHook
import net.zetetic.database.sqlcipher.SQLiteConnection
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

class AndroidRoomDatabaseFactory(
    private val context: Context
) : RoomDatabaseFactory {
    override fun createBuilder(
        encryptionKey: ByteArray,
        isProd: Boolean
    ): RoomDatabase.Builder<AppDatabase> {
        val appContext = context.applicationContext
        val dbFile = appContext.getDatabasePath(DatabaseConstants.DATABASE_NAME)

        // Modern SQLCipher (4.6.1+) requires explicit library loading.
        // This ensures the 16 KB aligned .so is mapped correctly.
        System.loadLibrary("sqlcipher")

        val hook = object : SQLiteDatabaseHook {
            override fun preKey(connection: SQLiteConnection?) = Unit

            override fun postKey(connection: SQLiteConnection?) {
                // If this is an upgrade from an older SQLCipher version, migrate the format.
                // executeForString is safer for PRAGMAs that return a value.
                connection?.executeForString("PRAGMA cipher_migrate", null, null)
            }
        }

        return Room
            .databaseBuilder<AppDatabase>(
                context = appContext,
                name = dbFile.absolutePath
            ).apply {
                AppMigrations.ALL.forEach { addMigrations(it) }
                // Safety: Never destructively migrate in Production.
                // If isProd=true, any missing migration will cause a Crash (fail-fast),
                // which is better than losing all user data.
                if (!isProd) {
                    fallbackToDestructiveMigration(dropAllTables = true)
                }
            }.openHelperFactory(SupportOpenHelperFactory(encryptionKey, hook, true))
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
    }

    override fun databaseFilePath(): String {
        val appContext = context.applicationContext
        return appContext.getDatabasePath(DatabaseConstants.DATABASE_NAME).absolutePath
    }

    override fun deleteDatabase() {
        val dbFile = context.applicationContext.getDatabasePath(DatabaseConstants.DATABASE_NAME)
        // Delete the main file and SQLite sidecar files that Room/WAL mode creates.
        for (suffix in listOf("", "-wal", "-shm", "-journal")) {
            File(dbFile.absolutePath + suffix).delete()
        }
    }
}
