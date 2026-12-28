package com.kmp.base.feature.market.data.repository

import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.Environment
import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

import io.ktor.client.engine.mock.respond

@OptIn(ExperimentalCoroutinesApi::class)
class MarketRepositoryTest {
    private val testDispatcher = StandardTestDispatcher()

    @Test
    fun `getMarketStream in DEMO mode returns simulated flow`() =
        runTest(testDispatcher) {
            val repo = MarketRepositoryImpl(
                httpClient = mockHttpClient(),
                environment = Environment.DEMO,
            )

            val items = repo.getMarketStream().first()
            assertTrue(items.isNotEmpty(), "DEMO mode should emit market items")
        }

    @Test
    fun `connectionState starts as Disconnected`() =
        runTest(testDispatcher) {
            val repo = MarketRepositoryImpl(
                httpClient = mockHttpClient(),
                environment = Environment.PRODUCTION,
            )
            assertIs<WebSocketConnectionState.Disconnected>(repo.connectionState.value)
        }

    @Test
    fun `simulated flow emits items with valid price`() =
        runTest(testDispatcher) {
            val repo = MarketRepositoryImpl(
                httpClient = mockHttpClient(),
                environment = Environment.DEMO,
            )

            val items = repo.getMarketStream().first()
            items.forEach { item ->
                assertTrue(item.currentPrice > 0, "Price must be positive: ${item.symbol}")
                assertTrue(item.symbol.isNotBlank(), "Symbol must not be blank")
            }
        }

    @Test
    fun `simulated flow emits exactly 100 items`() =
        runTest(testDispatcher) {
            val repo = MarketRepositoryImpl(
                httpClient = mockHttpClient(),
                environment = Environment.DEMO,
            )
            val items = repo.getMarketStream().first()
            assertTrue(items.size == 100, "Expected 100 items, got ${items.size}")
        }

    // Minimal HttpClient stub — only simulated (DEMO) path is tested here.
    // Real WebSocket path requires integration tests.
    private fun mockHttpClient() =
        io.ktor.client.HttpClient(
            io.ktor.client.engine.mock.MockEngine { _ ->
                respond(
                    content = "{}",
                    status = io.ktor.http.HttpStatusCode.OK,
                    headers = io.ktor.http.headersOf(
                        io.ktor.http.HttpHeaders.ContentType,
                        io.ktor.http.ContentType.Application.Json
                            .toString()
                    ),
                )
            }
        )
}
