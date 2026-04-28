package com.kmp.base.feature.market.api.repository

import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface MarketRepository {
    /**
     * Observable WebSocket connection state. Transitions:
     * Disconnected → Connecting → Connected → (Error → Reconnecting → Connecting) → ...
     */
    val connectionState: StateFlow<WebSocketConnectionState>

    /**
     * Emits real-time market updates. In DEMO flavor this is a simulated local flow;
     * in DEV/STAGING/PRODUCTION it connects via WebSocket with exponential backoff.
     */
    fun getMarketStream(): Flow<List<MarketItem>>
}
