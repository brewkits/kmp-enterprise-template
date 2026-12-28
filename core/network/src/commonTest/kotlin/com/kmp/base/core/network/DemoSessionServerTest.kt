package com.kmp.base.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The simulated backend ends sessions as a real one must, or the demo would hide a real bug. */
class DemoSessionServerTest {
    private val http = HttpClient(MockNetworkEngine.get(simulatedLatencyMs = 0L))
    private val base = Environment.DEMO.baseUrl.trimEnd('/')

    private suspend fun signIn(): Pair<String, String> {
        val answer = http.post("$base/v1/auth/login") {
            setBody("""{"email":"a@example.org","password":"password"}""")
        }
        val data = Json
            .parseToJsonElement(answer.bodyAsText())
            .jsonObject
            .getValue("data")
            .jsonObject

        fun token(name: String) = data.getValue(name).jsonPrimitive.content
        return token("accessToken") to token("refreshToken")
    }

    private suspend fun statusWith(access: String): Int {
        val answer = http.get("$base/v1/wallet") { header("Authorization", "Bearer $access") }
        return answer.status.value
    }

    private suspend fun refresh(token: String): Int {
        val answer = http.post("$base/v1/auth/token/refresh") { setBody("""{"refresh_token":"$token"}""") }
        return answer.status.value
    }

    @Test
    fun `logging out ends that session and no other`() =
        runTest {
            val (access, refresh) = signIn()
            val (otherAccess, _) = signIn()
            assertNotEquals(access, otherAccess)

            http.post("$base/v1/auth/logout") { setBody("""{"refresh_token":"$refresh"}""") }

            assertEquals(401, statusWith(access))
            assertEquals(401, refresh(refresh))
            assertEquals(200, statusWith(otherAccess))
        }

    @Test
    fun `deleting the account ends every session`() =
        runTest {
            val (access, refresh) = signIn()
            val (otherAccess, otherRefresh) = signIn()

            http.delete("$base/v1/account") { header("Authorization", "Bearer $access") }

            assertEquals(listOf(401, 401), listOf(statusWith(access), statusWith(otherAccess)))
            assertEquals(listOf(401, 401), listOf(refresh(refresh), refresh(otherRefresh)))
        }

    @Test
    fun `a wrong password opens nothing`() =
        runTest {
            val answer = http.post("$base/v1/auth/login") {
                setBody("""{"email":"a@example.org","password":"${MockNetworkEngine.REJECTED_PASSWORD}"}""")
            }
            assertEquals(400, answer.status.value)
        }
}
