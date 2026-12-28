package com.kmp.base.core.network

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSURL
import platform.Foundation.NSURLCache
import platform.Foundation.NSURLRequest
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * iOS keeps responses in a plain file unless told not to. The server here allows caching for an
 * hour, as a proxy or a careless backend might; the app must still keep nothing.
 */
@OptIn(ExperimentalAtomicApi::class)
class ResponseCacheTest {
    @Test
    fun `a balance is never kept in the system cache`() =
        runBlocking {
            val calls = AtomicInt(0)
            val server = embeddedServer(CIO, port = 0, host = "127.0.0.1") {
                routing {
                    get("/balance") {
                        call.response.header("Cache-Control", "max-age=3600")
                        call.respondText("balance ${calls.incrementAndFetch()}")
                    }
                }
            }.start(wait = false)
            val port = server.engine
                .resolvedConnectors()
                .first()
                .port
            val url = "http://127.0.0.1:$port/balance"
            val client = createHttpClient(Environment.DEV, engine = null) {}
            try {
                assertEquals("balance 1", client.get(url).bodyAsText())
                assertEquals("balance 2", client.get(url).bodyAsText(), "the second answer came from a cache")
                val stored = NSURLCache.sharedURLCache.cachedResponseForRequest(NSURLRequest(NSURL(string = url)))
                assertNull(stored)
            } finally {
                client.close()
                server.stop(0, 0)
            }
        }
}
