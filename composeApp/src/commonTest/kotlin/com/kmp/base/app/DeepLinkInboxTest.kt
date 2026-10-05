package com.kmp.base.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeepLinkInboxTest {
    @Test
    fun `consuming a link clears it`() {
        val inbox = DeepLinkInbox()
        inbox.post("kmpbase://market")
        inbox.consume("kmpbase://market")
        assertNull(inbox.pending.value)
    }

    @Test
    fun `consuming an older link never drops a newer one`() {
        val inbox = DeepLinkInbox()
        inbox.post("kmpbase://market")
        inbox.post("kmpbase://portfolio")
        inbox.consume("kmpbase://market")
        assertEquals("kmpbase://portfolio", inbox.pending.value)
    }
}
