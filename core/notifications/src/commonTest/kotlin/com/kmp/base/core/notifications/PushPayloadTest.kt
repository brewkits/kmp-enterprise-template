package com.kmp.base.core.notifications

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class PushPayloadTest {

    @Test
    internal fun testPushPayload_creation() {
        val data = mapOf("id" to "123", "action" to "open_order")
        val payload = PushPayload(
            title = "New Order",
            body = "You have a new order #123",
            data = data
        )

        assertEquals("New Order", payload.title)
        assertEquals("You have a new order #123", payload.body)
        assertEquals(2, payload.data.size)
        assertEquals("123", payload.data["id"])
        assertEquals("open_order", payload.data["action"])
    }

    @Test
    internal fun testPushPayload_emptyDataByDefault() {
        val payload = PushPayload(
            title = "Alert",
            body = "System maintenance at midnight"
        )

        assertEquals("Alert", payload.title)
        assertEquals("System maintenance at midnight", payload.body)
        assertTrue(payload.data.isEmpty())
    }
}
