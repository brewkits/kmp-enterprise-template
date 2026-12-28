package com.kmp.base.push

import com.kmp.base.core.common.sync.OutboxTask
import com.kmp.base.core.common.sync.OutboxTaskType
import com.kmp.base.core.common.sync.OutboxWriter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PushRegistrarTest {
    private class Recorder : OutboxWriter {
        val queued = mutableListOf<Pair<String, String>>()
        var drains = 0
        var deletions = 0

        override suspend fun replace(
            type: String,
            payload: String
        ) {
            queued += type to payload
        }
    }

    private fun TestScope.registrar(
        recorder: Recorder,
        signedIn: Boolean = true,
        token: suspend () -> String? = { "token-1" }
    ) = PushRegistrar(
        currentToken = token,
        deleteToken = { recorder.deletions++ },
        outbox = { recorder },
        drainOutbox = { recorder.drains++ },
        isSignedIn = { signedIn },
        scope = this
    )

    @Test
    fun `register queues the current token and drains the outbox`() =
        runTest {
            val recorder = Recorder()
            registrar(recorder).register()
            advanceUntilIdle()

            assertEquals(listOf(OutboxTaskType.REGISTER_PUSH_TOKEN to "token-1"), recorder.queued)
            assertEquals(1, recorder.drains)
        }

    @Test
    fun `nothing is queued while signed out`() =
        runTest {
            val recorder = Recorder()
            registrar(recorder, signedIn = false).onNewToken("rotated")
            advanceUntilIdle()

            assertTrue(recorder.queued.isEmpty())
        }

    @Test
    fun `nothing is queued before the platform has a token`() =
        runTest {
            val recorder = Recorder()
            registrar(recorder, token = { null }).register()
            advanceUntilIdle()

            assertTrue(recorder.queued.isEmpty())
        }

    @Test
    fun `a failing token provider does not crash the caller`() =
        runTest {
            val recorder = Recorder()
            registrar(recorder, token = { error("no Firebase") }).register()
            advanceUntilIdle()

            assertTrue(recorder.queued.isEmpty())
        }

    @Test
    fun `unregister deletes the token`() =
        runTest {
            val recorder = Recorder()
            registrar(recorder).unregister()
            advanceUntilIdle()

            assertEquals(1, recorder.deletions)
        }

    @Test
    fun `handler sends only push tasks and reports a failed send`() =
        runTest {
            val handler = PushTokenTaskHandler { it == "good" }
            val task = OutboxTask(id = 1, type = OutboxTaskType.REGISTER_PUSH_TOKEN, payload = "bad")

            assertTrue(handler.canHandle(task))
            assertFalse(handler.canHandle(task.copy(type = "OTHER")))
            assertFalse(handler.handle(task))
            assertTrue(handler.handle(task.copy(payload = "good")))
        }
}
