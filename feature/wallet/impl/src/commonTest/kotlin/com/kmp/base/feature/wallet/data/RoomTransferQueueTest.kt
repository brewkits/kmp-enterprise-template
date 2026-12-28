package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

/** The real queue, outbox worker and network client; only the table and the server are fakes. */
class RoomTransferQueueTest {
    private object Tokens : TokenProvider {
        override suspend fun getAccessToken() = "a"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = null

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val dao = InMemoryOutboxDao()
    private var now = 1_000_000_000_000L
    private var online = true
    private val sentKeys = mutableListOf<String?>()

    /** What the server answers, called once per request that reaches it. */
    private var answer: suspend () -> Pair<Int, String> = { 201 to SENT }

    private val remote = WalletRemoteDataSource(
        NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = Tokens,
            authConfig = AuthConfig.EMPTY,
            json = Json { ignoreUnknownKeys = true },
            engine = MockEngine { request ->
                sentKeys += request.headers["X-Idempotency-Key"]
                val (status, body) = answer()
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                respond(body, HttpStatusCode.fromValue(status), json)
            },
            connectivityChecker = { online },
        ),
        ConfigurableErrorNormalizer(),
    )
    private val queue: RoomTransferQueue = RoomTransferQueue({ dao }, remote, { worker }, nowMillis = { now })
    private val worker: SyncWorker by lazy { SyncWorker(listOf(queue)) }

    // Real time: under runTest's virtual clock the worker's 30 s limit per task would run out at
    // once, while the network client is still working on another thread.
    private fun test(block: suspend CoroutineScope.() -> Unit) {
        runTest { withContext(Dispatchers.Default, block) }
    }

    private suspend fun enqueue(key: String = "k") {
        val transfer = QueuedTransfer("p", "Ava", 2_500, "USD", null, key, confirmedAtMillis = now)
        queue.enqueue(transfer)
    }

    private suspend fun waiting() = queue.queued.first()

    private suspend fun reasons() = queue.unsent.first().map { it.reason }

    private fun refusal(code: String) = """{"error":{"code":"$code"}}"""

    @Test
    fun aPermanentRefusalIsReportedOnceAndNeverRetried() =
        test {
            val cases = listOf(
                422 to "insufficient_funds" to UnsentReason.INSUFFICIENT_FUNDS,
                422 to "limit_exceeded" to UnsentReason.REFUSED,
                400 to "invalid_transfer" to UnsentReason.REFUSED,
                403 to "account_closed" to UnsentReason.REFUSED,
                404 to "unknown_payee" to UnsentReason.REFUSED,
            )
            for ((refused, reason) in cases) {
                val (status, code) = refused
                sentKeys.clear()
                answer = { status to refusal(code) }
                enqueue()
                queue.sendNow()
                queue.sendNow()

                assertEquals(listOf(reason), reasons(), "$status $code")
                assertEquals(emptyList(), waiting())
                assertEquals(1, sentKeys.size)
                queue.acknowledge("k")
                assertEquals(emptyList(), reasons())
            }
        }

    @Test
    fun aTemporaryFailureKeepsTheTransferAndItsKey() =
        test {
            enqueue()
            for (status in listOf(500, 503, 409, 429, 408)) {
                answer = { status to "{}" }
                queue.sendNow()
                assertEquals("k", waiting().single().idempotencyKey, "$status")
            }
            answer = { 201 to SENT }
            queue.sendNow()
            assertEquals(emptyList(), waiting())
            assertEquals(setOf<String?>("k"), sentKeys.toSet())
        }

    @Test
    fun whileOfflineARetryNeverHidesCancel() =
        test {
            online = false
            enqueue()
            queue.sendNow()

            // "Maybe sent" hides the Cancel button, so it must not be written even for a moment.
            assertEquals(0, dao.payloadUpdates)
            assertFalse(waiting().single().maybeSent)
        }

    @Test
    fun aTransferNeverTriedCanBeCancelled() =
        test {
            online = false
            enqueue("a")
            enqueue("b")
            queue.sendNow()

            assertTrue(queue.cancel("a"))
            online = true
            queue.sendNow()
            assertEquals(listOf<String?>("b"), sentKeys)
            assertFalse(queue.cancel("a"))
        }

    @Test
    fun aTransferThatMayHaveArrivedCannotBeCancelled() =
        test {
            enqueue()
            answer = { 503 to "{}" }
            queue.sendNow()

            assertTrue(waiting().single().maybeSent)
            assertFalse(queue.cancel("k"))
            assertEquals(1, waiting().size)

            // Offline afterwards proves nothing about the earlier attempt.
            online = false
            queue.sendNow()
            assertTrue(waiting().single().maybeSent)
        }

    @Test
    fun aThrottledAttemptWasNotCarriedOutSoCancellingStaysPossible() =
        test {
            enqueue()
            answer = { 429 to "{}" }
            queue.sendNow()
            assertTrue(queue.cancel("k"))
        }

    @Test
    fun cancellingWhileItIsBeingSentWaitsAndReportsThatItIsTooLate() =
        test {
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            answer = {
                started.complete(Unit)
                release.await()
                201 to SENT
            }
            enqueue()
            val sending = launch { queue.sendNow() }
            started.await()
            val cancelled = async { queue.cancel("k") }
            release.complete(Unit)

            assertFalse(cancelled.await())
            sending.join()
        }

    @Test
    fun anExpiredTransferIsReportedAndNeverSent() =
        test {
            enqueue()
            now += QueuedTransfer.VALID_FOR.inWholeMilliseconds + 1
            queue.sendNow()

            assertEquals(listOf(UnsentReason.EXPIRED), reasons())
            assertEquals(emptyList(), sentKeys)
        }

    @Test
    fun theBackgroundWorkerDoesNotSendAnExpiredTransferEither() =
        test {
            enqueue()
            now += QueuedTransfer.VALID_FOR.inWholeMilliseconds + 1
            worker.performFullSync(
                com.kmp.base.core.database
                    .RoomOutboxDataSource(dao)
            )

            assertEquals(listOf(UnsentReason.EXPIRED), reasons())
            assertEquals(emptyList(), sentKeys)
        }

    @Test
    fun aTransferParkedAfterItsRetriesStillExpires() =
        test {
            enqueue()
            dao.rows.value = dao.rows.value.map { it.copy(retryCount = SyncWorker.MAX_RETRIES) }
            now += QueuedTransfer.VALID_FOR.inWholeMilliseconds + 1
            queue.sendDue()
            assertEquals(listOf(UnsentReason.EXPIRED), reasons())
        }

    @Test
    fun aClockSetBackDoesNotKeepATransferAliveForever() =
        test {
            enqueue()
            now -= 48.hours.inWholeMilliseconds
            queue.sendNow()
            assertEquals(listOf(UnsentReason.EXPIRED), reasons())
        }

    @Test
    fun signingOutMidSendStopsTheRestAndLeavesNothingBehind() =
        test {
            answer = {
                // The outbox is wiped while the first transfer is on its way.
                dao.deleteAll()
                422 to refusal("insufficient_funds")
            }
            enqueue("a")
            enqueue("b")
            assertEquals(2, queue.count())
            queue.sendNow()

            assertEquals(listOf<String?>("a"), sentKeys)
            assertEquals(emptyList(), dao.rows.value)
        }

    private companion object {
        const val SENT =
            """{"data":{"id":"t","title":"Ava","category":"TRANSFER",""" +
                """"amountMinor":-2500,"currency":"USD","timestampMillis":1}}"""
    }
}
