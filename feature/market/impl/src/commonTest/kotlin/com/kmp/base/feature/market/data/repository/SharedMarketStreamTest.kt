package com.kmp.base.feature.market.data.repository

import com.kmp.base.core.network.Environment
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedMarketStreamTest {
    @Test
    fun `every collector sees the same prices and the demo starts from plausible ones`() =
        runTest {
            val client = HttpClient(MockEngine { respond("") })
            val repository = MarketRepositoryImpl(client, Environment.DEMO, scope = backgroundScope)

            val first = repository.getMarketStream().first()
            val second = repository.getMarketStream().first()

            assertEquals(first, second)
            assertEquals(64200.0, first.first { it.symbol == "BTC" }.currentPrice)
        }
}
