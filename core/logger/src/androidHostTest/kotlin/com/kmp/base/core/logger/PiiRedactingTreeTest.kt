package com.kmp.base.core.logger

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PiiRedactingTreeTest {
    private class Capture : LogTree {
        var throwable: Throwable? = null
        var message: String? = null

        override fun log(
            level: AppLogLevel,
            tag: String,
            message: String,
            throwable: Throwable?
        ): Boolean {
            this.message = message
            this.throwable = throwable
            return true
        }
    }

    @Test
    fun `a redacted exception keeps the original stack frames so crash grouping still works`() {
        val capture = Capture()
        val tree = PiiRedactingTree(delegate = capture, isDebug = false)
        val original = IllegalStateException("lookup failed for jane@example.com", RuntimeException("token=abc123"))

        tree.log(AppLogLevel.ERROR, "T", "user jane@example.com", original)

        val sent = assertNotNull(capture.throwable)
        assertFalse(sent.message.orEmpty().contains("jane@example.com"))
        assertTrue(sent.message.orEmpty().startsWith("IllegalStateException"))
        assertContentEquals(original.stackTrace, sent.stackTrace)
        assertFalse(
            sent.cause
                ?.message
                .orEmpty()
                .contains("abc123")
        )
        assertFalse(capture.message.orEmpty().contains("jane@example.com"))
    }
}
