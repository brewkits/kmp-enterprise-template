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
import kotlin.test.assertIs
import io.ktor.client.engine.mock.respond
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.toList
import com.kmp.base.core.common.model.DataResult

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
        engine: io.ktor.client.engine.HttpClientEngine? = null,
        crypto: AesCrypto = PlainCrypto,
        userDao: suspend () -> UserDao
    ) = UserRepositoryImpl(
        remoteDataSource = UserRemoteDataSource(
            NetworkClient(Environment.DEMO, NoTokens, AuthConfig.EMPTY, Json, engine),
            PassThroughNormalizer,
            UserRepositoryTest.FakeLocalStorage(),
            AppFlavor.DEMO
        ),
        userDao = userDao,
        localStorage = UserRepositoryTest.FakeLocalStorage(),
        crypto = crypto,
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

    // ── getProfile ──────────────────────────────────────────────────────────

    private fun failingServer() =
        io.ktor.client.engine.mock.MockEngine { _ ->
            respond("", io.ktor.http.HttpStatusCode.InternalServerError)
        }

    @Test
    fun `the cached profile is emitted first and then the fresh one which is cached`() =
        runTest {
            val dao = FakeUserDao().apply { insertUser(UserEntity("1", "old@b.c", "Old", null, null)) }
            val results = repository { dao }.getProfile("1").toList()

            assertEquals(listOf("Old", "Demo Admin"), results.map { (it as DataResult.Success).data.name })
            assertEquals(
                "Demo Admin",
                dao.users.value
                    .single()
                    .name
            )
        }

    @Test
    fun `a server error with nothing cached is reported`() =
        runTest {
            val results = repository(engine = failingServer()) { FakeUserDao() }.getProfile("2").toList()

            assertIs<DataResult.Error>(results.single())
        }

    @Test
    fun `a server error after a cached profile keeps the cached one`() =
        runTest {
            val dao = FakeUserDao().apply { insertUser(UserEntity("2", "a@b.c", "Cached", null, null)) }
            val results = repository(engine = failingServer()) { dao }.getProfile("2").toList()

            assertEquals("Cached", (results.single() as DataResult.Success).data.name)
        }

    @Test
    fun `a non-numeric id is answered from cache without a request`() =
        runTest {
            val dao = FakeUserDao().apply { insertUser(UserEntity("abc", "a@b.c", "Local", null, null)) }

            val cached = repository { dao }.getProfile("abc").toList()
            val missing = repository { FakeUserDao() }.getProfile("xyz").toList()

            assertEquals("Local", (cached.single() as DataResult.Success).data.name)
            assertIs<DataResult.Error>(missing.single())
        }

    @Test
    fun `a cached profile that no longer decrypts is discarded and is not fatal`() =
        runTest {
            val brokenKey = object : AesCrypto {
                override suspend fun encrypt(plainText: String) = plainText

                override suspend fun decrypt(cipherText: String): String = error("key changed")
            }
            val dao = FakeUserDao().apply { insertUser(UserEntity("abc", "a@b.c", "Local", null, null)) }

            val flowUser = repository(crypto = brokenKey) { dao }.getUserFlow().first()

            assertEquals(null, flowUser)
            assertTrue(dao.users.value.isEmpty())
        }
}
