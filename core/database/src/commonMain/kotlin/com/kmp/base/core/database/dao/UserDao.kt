package com.kmp.base.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import com.kmp.base.core.database.entity.UserEntity

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE id = :id")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users")
    fun getAllUsersFlow(): Flow<List<UserEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    /**
     * Atomically replaces the stored user record.
     *
     * FIX: `clearAll()` followed by `insertUser()` was not atomic — if insertUser()
     * failed after clearAll(), the app was left with no user in the DB.
     * @Transaction wraps both operations in a single SQLite transaction.
     */
    @Transaction
    suspend fun replaceUser(user: UserEntity) {
        clearAll()
        insertUser(user)
    }

    @Query("DELETE FROM users")
    suspend fun clearAll()
}
