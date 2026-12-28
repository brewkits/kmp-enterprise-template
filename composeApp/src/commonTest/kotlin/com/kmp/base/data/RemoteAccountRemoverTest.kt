package com.kmp.base.data

import com.kmp.base.core.common.util.AccountRemoval
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class RemoteAccountRemoverTest {
    private object Tokens : TokenProvider {
        override suspend fun getAccessToken() = "access"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = "refresh"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val log = mutableListOf<String>()

    private val session = object : SessionManager {
        override val isLoggedIn = true
        override val userId: String? = "u"

        override fun onLoginSuccess(userId: String?) = Unit

        override suspend fun logout() {
            log += "wipe"
        }
    }

    private suspend fun delete(
        status: HttpStatusCode?,
        identityConfirmed: Boolean = true,
    ): AccountRemoval {
        val engine = MockEngine { request ->
            check(request.method == HttpMethod.Delete && request.url.encodedPath == "/v1/account")
            log += "request"
            respond("", status ?: error("connection lost"))
        }
        val client = NetworkClient(Environment.DEMO, Tokens, AuthConfig.EMPTY, Json, engine)
        return RemoteAccountRemover(client, session) { identityConfirmed }.deleteAccount()
    }

    @Test
    fun theDeviceIsWipedOnlyAfterTheServerConfirmed() =
        runTest {
            assertEquals(AccountRemoval.DELETED, delete(HttpStatusCode.NoContent))
            assertEquals(listOf("request", "wipe"), log)
        }

    @Test
    fun withoutAConfirmationNothingIsWiped() =
        runTest {
            assertEquals(AccountRemoval.NOT_EMPTY, delete(HttpStatusCode.Conflict))
            assertEquals(AccountRemoval.FAILED, delete(HttpStatusCode.NotFound))
            assertEquals(AccountRemoval.FAILED, delete(null))
            assertEquals(false, "wipe" in log)
        }

    @Test
    fun someoneElseHoldingThePhoneCannotDeleteTheAccount() =
        runTest {
            assertEquals(AccountRemoval.DECLINED, delete(HttpStatusCode.NoContent, identityConfirmed = false))
            assertEquals(emptyList(), log)
        }
}
