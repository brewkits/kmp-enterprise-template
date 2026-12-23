package com.kmp.base.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kmp.base.core.database.dao.UserDao
import com.kmp.base.core.database.entity.UserEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class DatabaseUserTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: UserDao

    @Before
    fun setup() {
        db = Room
            .inMemoryDatabaseBuilder(
                ApplicationProvider.getApplicationContext(),
                AppDatabase::class.java
            ).allowMainThreadQueries()
            .build()
        dao = db.userDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `user - insert and fetch works`() =
        runTest {
            val user = UserEntity(id = "1", email = "test@example.com", name = "Test User", avatar = null, phone = null)
            dao.insertUser(user)

            val result = dao.getUserById("1")
            assertEquals("test@example.com", result?.email)
        }

    @Test
    fun `replaceUser - clears old user and inserts new one`() =
        runTest {
            dao.insertUser(UserEntity(id = "1", email = "old@example.com", name = "Old", avatar = null, phone = null))

            val newUser = UserEntity(id = "2", email = "new@example.com", name = "New", avatar = null, phone = null)
            dao.replaceUser(newUser)

            assertTrue(dao.getUserById("1") == null)
            assertEquals("New", dao.getUserById("2")?.name)
        }

    @Test
    fun `getAllUsersFlow - reflects real-time changes`() =
        runTest {
            dao.insertUser(UserEntity(id = "1", email = "a@a.com", name = "A", avatar = null, phone = null))

            val flow = dao.getAllUsersFlow()
            assertEquals(1, flow.first().size)

            dao.insertUser(UserEntity(id = "2", email = "b@b.com", name = "B", avatar = null, phone = null))
            assertEquals(2, flow.first().size)
        }
}
