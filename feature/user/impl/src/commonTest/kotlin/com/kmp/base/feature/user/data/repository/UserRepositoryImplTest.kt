package com.kmp.base.feature.user.data.repository

import com.kmp.base.core.database.dao.UserDao
import com.kmp.base.core.database.entity.UserEntity
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.storage.AesCrypto
import com.kmp.base.feature.user.data.remote.UserRemoteDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

internal class UserRepositoryImplTest {
    private class FakeUserDao : UserDao {
        val users = MutableStateFlow<List<UserEntity>>(emptyList())

        override suspend fun getUserById(id: String) = users.value.firstOrNull { it.id == id }

        override fun getAllUsersFlow(): Flow<List<UserEntity>> = users

        override suspend fun insertUser(user: UserEntity) {
            users.value = users.value + user
        }

        override suspend fun clearAll() {
            users.value = emptyList()
        }
    }

    private object PlainCrypto : AesCrypto {
        override suspend fun encrypt(plainText: String) = plainText

        override suspend fun decrypt(cipherText: String) = cipherText
    }

    private object NoTokens : TokenProvider {
        override suspend fun getAccessToken(): String? = null

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken(): String? = null

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private object PassThroughNormalizer : ErrorNormalizer {
        override fun normalize(
            httpStatusCode: Int?,
            apiError: ApiError?,
            throwable: Throwable?
        ) = apiError ?: ApiError(messageKey = "error.unknown")
    }

    private fun repository(
        ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Unconfined,
        userDao: suspend () -> UserDao
    ) = UserRepositoryImpl(
        remoteDataSource = UserRemoteDataSource(
            NetworkClient(Environment.DEMO, NoTokens, AuthConfig.EMPTY, Json),
            PassThroughNormalizer,
            UserRepositoryTest.FakeLocalStorage(),
            AppFlavor.DEMO
        ),
        userDao = userDao,
        localStorage = UserRepositoryTest.FakeLocalStorage(),
        crypto = PlainCrypto,
        ioDispatcher = ioDispatcher
    )

    @Test
    fun `constructing the repository does not touch the database`() {
        // Construction happens on the main thread (view models, logout). It used to force
        // AppDatabase to be resolved with runBlocking, freezing the UI during database start-up.
        var opened = 0
        repository {
            opened++
            FakeUserDao()
        }

        assertEquals(0, opened)
    }

    @Test
    fun `the database is opened on first use`() =
        runTest {
            val dao = FakeUserDao().apply { insertUser(UserEntity("1", "a@b.c", "Alice", null, null)) }
            var opened = 0
            val repo = repository {
                opened++
                dao
            }

            val user = repo.getUserFlow().first()

            assertEquals("Alice", user?.name)
            assertEquals(1, opened)
        }
}
