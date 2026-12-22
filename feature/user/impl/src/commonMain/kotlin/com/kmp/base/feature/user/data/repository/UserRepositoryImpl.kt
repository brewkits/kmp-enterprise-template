package com.kmp.base.feature.user.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.repository.BaseRepository
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.core.database.dao.UserDao
import com.kmp.base.core.database.entity.UserEntity
import com.kmp.base.feature.user.api.UserRepository
import com.kmp.base.feature.user.api.User
import com.kmp.base.feature.user.data.remote.UserRemoteDataSource
import com.kmp.base.core.storage.AesCrypto
import com.kmp.base.feature.user.api.local.clearUserAuthData
import com.kmp.base.feature.user.impl.data.local.removeUserInfo
import com.kmp.base.core.common.cleanup.GlobalCleanupRegistry
import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * Clean Architecture Repository Implementation.
 */
class UserRepositoryImpl(
    private val remoteDataSource: UserRemoteDataSource,
    /**
     * Suspends until the database is open. Taking a [UserDao] directly forced Koin to resolve
     * AppDatabase with runBlocking whenever this repository was constructed, which happens on
     * the main thread (view models, logout), freezing the UI for the whole database start-up,
     * including the one-time encryption migration on iOS.
     */
    private val userDao: suspend () -> UserDao,
    private val localStorage: LocalStorage,
    private val crypto: AesCrypto,
    private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO
) : BaseRepository(),
    UserRepository {
    init {
        // Register with GlobalCleanupRegistry so logout/account-deletion handlers
        // automatically clear user data without each new feature having to be manually
        // wired into the logout flow.
        GlobalCleanupRegistry.register("user") {
            localStorage.clearUserAuthData()
            localStorage.removeUserInfo()
            userDao().clearAll()
        }
    }

    override suspend fun getProfile(id: String): Flow<DataResult<User>> =
        flow {
            // 1. Try to get from Local Database first
            val localUser = userDao().getUserById(id)?.let { cached ->
                decryptOrDiscard(cached)?.also { emit(DataResult.Success(it)) }
            }

            // 2. Fetch from Remote
            val numericId = id.toLongOrNull()
            if (numericId == null) {
                // The profile endpoint is keyed by a number; other ids only have the cached copy.
                AppLogger.w("UserRepositoryImpl", "Profile id is not numeric; skipping the remote fetch")
                if (localUser == null) {
                    emit(
                        DataResult.Error(
                            com.kmp.base.core.error.model
                                .ApiError(messageKey = "error_generic")
                        )
                    )
                }
                return@flow
            }
            val remoteResult = remoteDataSource.getProfile(numericId)
            when (remoteResult) {
                is NetworkResult.Success -> {
                    val user = remoteResult.data
                    if (user != null) {
                        try {
                            encryptAndSaveUser(user)
                        } catch (e: Exception) {
                            // FIX: AES-GCM encryption can throw if the Android KeyStore is
                            // temporarily unavailable (TEE reset, Strongbox error on older
                            // devices). Failing silently here is safer than crashing: the
                            // user still sees their profile from the network response, and
                            // it will be cached on the next successful launch.
                            AppLogger.e("UserRepositoryImpl", "Failed to encrypt+save user profile — data not cached", e)
                        }
                        emit(DataResult.Success(user))
                    }
                }

                is NetworkResult.Error -> {
                    // Emit error only if there was no cached data — having stale data is
                    // better than showing an error screen when the user is offline.
                    if (localUser == null) {
                        emit(
                            DataResult.Error(
                                remoteResult.apiError ?: com.kmp.base.core.error.model.ApiError(
                                    messageKey = "error.network_failed"
                                )
                            )
                        )
                    }
                }
            }
        }.flowOn(ioDispatcher)

    override fun getUserFlow(): Flow<User?> =
        flow { emitAll(userDao().getAllUsersFlow()) }
            .map { list ->
                list.firstOrNull()?.let { decryptOrDiscard(it) }
            }.flowOn(ioDispatcher)

    /**
     * A cached row that no longer decrypts (field key rotated or lost, e.g. after a Keystore
     * reset) used to throw out of the flow and break the profile screen for good. Treat it as
     * a cache miss and drop the row; the next remote fetch repopulates it.
     */
    private suspend fun decryptOrDiscard(entity: UserEntity): User? =
        try {
            decryptUser(entity)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            AppLogger.w("UserRepositoryImpl", "Cached profile could not be decrypted; discarding it", e)
            runCatching { userDao().clearAll() }
            null
        }

    private suspend fun decryptUser(entity: UserEntity): User =
        User(
            id = entity.id,
            email = crypto.decrypt(entity.email),
            name = entity.name,
            avatar = entity.avatar,
            phone = entity.phone?.let { crypto.decrypt(it) }
        )

    private suspend fun encryptAndSaveUser(user: User) {
        val encryptedEntity = UserEntity(
            id = user.id,
            email = crypto.encrypt(user.email),
            name = user.name,
            avatar = user.avatar,
            phone = user.phone?.let { crypto.encrypt(it) }
        )
        // FIX: clearAll() + insertUser() was not atomic — if insert failed after clear,
        // the app had no user record. replaceUser() wraps both ops in @Transaction.
        userDao().replaceUser(encryptedEntity)
    }

    override suspend fun clearUserData() {
        // Delegate to GlobalCleanupRegistry so all registered modules are cleared
        // in one call. The "user" handler registered in init{} covers auth data + DAO.
        // Additional feature handlers (e.g. "chat", "notifications") are cleared here
        // automatically as long as they registered via GlobalCleanupRegistry.register().
        GlobalCleanupRegistry.runAll()
    }
}
