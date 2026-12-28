package com.kmp.base.core.navigation

import io.kotest.property.Arb
import io.kotest.property.arbitrary.string
import io.kotest.property.arbitrary.of
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Property-based tests for [DeepLinkRouter].
 *
 * Security focus: the router is a boundary that receives external URI strings
 * (push notifications, other apps, QR codes). It must never crash and must
 * reject all malformed or injection-attempt inputs.
 */
class DeepLinkRouterPropertyTest {
    @Test
    fun `parse never throws on arbitrary URI strings`() =
        runTest {
            checkAll(Arb.string(0, 1024)) { input ->
                runCatching { DeepLinkRouter.parse(input) }
                    .onFailure { throw AssertionError("parse crashed on input: '$input'", it) }
            }
        }

    @Test
    fun `parse returns null for URIs longer than 512 characters`() =
        runTest {
            // Generate strings of length 513-1024 — all must be rejected
            checkAll(Arb.string(513, 1024)) { input ->
                val result = DeepLinkRouter.parse(input)
                assertNull(result, "Expected null for oversized input (len=${input.length})")
            }
        }

    @Test
    fun `parse returns null for non-kmpbase scheme URIs`() =
        runTest {
            val badSchemes = listOf(
                "https://example.com/path",
                "javascript:alert(1)",
                "data:text/html,<script>alert(1)</script>",
                "file:///etc/passwd",
                "ftp://server.com",
                "intent://settings",
            )
            checkAll(Arb.of(badSchemes)) { uri ->
                val result = DeepLinkRouter.parse(uri)
                assertNull(result, "Expected null for non-kmpbase scheme: '$uri'")
            }
        }

    @Test
    fun `parse is idempotent — same input always produces same output`() =
        runTest {
            checkAll(iterations = 50, Arb.string(0, 512)) { input ->
                val first = DeepLinkRouter.parse(input)
                val second = DeepLinkRouter.parse(input)
                assertTrue(first == second, "Non-deterministic result for: '$input'")
            }
        }
}
