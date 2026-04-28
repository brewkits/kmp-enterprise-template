package com.kmp.base.core.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import com.kmp.base.core.database.dao.CacheMetadataDao
import com.kmp.base.core.database.dao.UserDao
import com.kmp.base.core.database.dao.OutboxDao
import com.kmp.base.core.database.entity.CacheMetadataEntity
import com.kmp.base.core.database.entity.UserEntity
import com.kmp.base.core.database.entity.OutboxEntity

@Database(
    entities = [
        UserEntity::class,
        OutboxEntity::class,
        CacheMetadataEntity::class,
    ],
    version = 4,
    exportSchema = true
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao

    abstract fun outboxDao(): OutboxDao

    abstract fun cacheMetadataDao(): CacheMetadataDao
}
