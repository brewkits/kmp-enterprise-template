package com.kmp.base.core.error.strategy

import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BuiltInStrategiesTest {
    // ── standard() ────────────────────────────────────────────────────────────

    @Test
    fun `standard - 401 is CRITICAL LOGOUT`() {
        val s = BuiltInStrategies.standard()
        assertEquals(ErrorSeverity.CRITICAL, s.mapSeverity(401, null, null))
        assertEquals(ErrorAction.LOGOUT, s.mapAction(401, null, null))
    }

    @Test
    fun `standard - 403 is CRITICAL LOGOUT`() {
        val s = BuiltInStrategies.standard()
        assertEquals(ErrorSeverity.CRITICAL, s.mapSeverity(403, null, null))
        assertEquals(ErrorAction.LOGOUT, s.mapAction(403, null, null))
    }

    @Test
    fun `standard - 503 is LOW RETRY`() {
        val s = BuiltInStrategies.standard()
        assertEquals(ErrorSeverity.LOW, s.mapSeverity(503, null, null))
        assertEquals(ErrorAction.RETRY, s.mapAction(503, null, null))
    }

    @Test
    fun `standard - 500 through 502 are HIGH NONE`() {
        val s = BuiltInStrategies.standard()
        for (code in listOf(500, 501, 502)) {
            assertEquals(ErrorSeverity.HIGH, s.mapSeverity(code, null, null), "code=$code")
            assertEquals(ErrorAction.NONE, s.mapAction(code, null, null), "code=$code")
        }
    }

    @Test
    fun `standard - 404 is MEDIUM NONE`() {
        val s = BuiltInStrategies.standard()
        assertEquals(ErrorSeverity.MEDIUM, s.mapSeverity(404, null, null))
        assertEquals(ErrorAction.NONE, s.mapAction(404, null, null))
    }

    @Test
    fun `standard - 400 is LOW NONE`() {
        val s = BuiltInStrategies.standard()
        assertEquals(ErrorSeverity.LOW, s.mapSeverity(400, null, null))
        assertEquals(ErrorAction.NONE, s.mapAction(400, null, null))
    }

    @Test
    fun `standard - 422 is LOW NONE`() {
        val s = BuiltInStrategies.standard()
        assertEquals(ErrorSeverity.LOW, s.mapSeverity(422, null, null))
        assertEquals(ErrorAction.NONE, s.mapAction(422, null, null))
    }

    @Test
    fun `standard - null code network error is MEDIUM RETRY`() {
        val s = BuiltInStrategies.standard()
        assertEquals(ErrorSeverity.MEDIUM, s.mapSeverity(null, null, null))
        assertEquals(ErrorAction.RETRY, s.mapAction(null, null, null))
    }

    @Test
    fun `standard - messageKey is always non-blank`() {
        val s = BuiltInStrategies.standard()
        for (code in listOf(200, 400, 401, 404, 500, 503, null)) {
            assertTrue(s.mapMessageKey(code, null, null).isNotBlank(), "blank key for code=$code")
        }
    }

    @Test
    fun `standard - timeout exception maps to LOW RETRY`() {
        val s = BuiltInStrategies.standard()
        val ex = io.ktor.client.plugins
            .HttpRequestTimeoutException("url", 30_000L)
        assertEquals(ErrorSeverity.LOW, s.mapSeverity(null, null, ex))
        assertEquals(ErrorAction.RETRY, s.mapAction(null, null, ex))
    }

    // ── strict() ──────────────────────────────────────────────────────────────

    @Test
    fun `strict - 401 is CRITICAL LOGOUT session expired not access denied`() {
        val s = BuiltInStrategies.strict()
        assertEquals(ErrorSeverity.CRITICAL, s.mapSeverity(401, null, null))
        assertEquals(ErrorAction.LOGOUT, s.mapAction(401, null, null))
    }

    @Test
    fun `strict - 403 is CRITICAL LOGOUT access denied separate message key`() {
        val s = BuiltInStrategies.strict()
        assertEquals(ErrorSeverity.CRITICAL, s.mapSeverity(403, null, null))
        assertEquals(ErrorAction.LOGOUT, s.mapAction(403, null, null))
    }

    @Test
    fun `strict - 401 and 403 have different message keys`() {
        val s = BuiltInStrategies.strict()
        val key401 = s.mapMessageKey(401, null, null)
        val key403 = s.mapMessageKey(403, null, null)
        assertTrue(key401 != key403, "strict 401 and 403 must have distinct message keys")
    }

    @Test
    fun `strict - 5xx is CRITICAL NONE`() {
        val s = BuiltInStrategies.strict()
        assertEquals(ErrorSeverity.CRITICAL, s.mapSeverity(500, null, null))
        assertEquals(ErrorAction.NONE, s.mapAction(500, null, null))
    }

    @Test
    fun `strict - 4xx client errors are HIGH NONE`() {
        val s = BuiltInStrategies.strict()
        assertEquals(ErrorSeverity.HIGH, s.mapSeverity(400, null, null))
        assertEquals(ErrorSeverity.HIGH, s.mapSeverity(404, null, null))
        assertEquals(ErrorSeverity.HIGH, s.mapSeverity(422, null, null))
    }

    @Test
    fun `strict - null code is CRITICAL RETRY`() {
        val s = BuiltInStrategies.strict()
        assertEquals(ErrorSeverity.CRITICAL, s.mapSeverity(null, null, null))
        assertEquals(ErrorAction.RETRY, s.mapAction(null, null, null))
    }

    // ── lenient() ─────────────────────────────────────────────────────────────

    @Test
    fun `lenient - 401 is MEDIUM LOGOUT softer than strict`() {
        val s = BuiltInStrategies.lenient()
        assertEquals(ErrorSeverity.MEDIUM, s.mapSeverity(401, null, null))
        assertEquals(ErrorAction.LOGOUT, s.mapAction(401, null, null))
    }

    @Test
    fun `lenient - all non-auth errors are LOW`() {
        val s = BuiltInStrategies.lenient()
        for (code in listOf(400, 404, 500, 503)) {
            assertEquals(ErrorSeverity.LOW, s.mapSeverity(code, null, null), "code=$code")
        }
    }

    // ── retryFocused() ────────────────────────────────────────────────────────

    @Test
    fun `retryFocused - 401 still forces LOGOUT`() {
        val s = BuiltInStrategies.retryFocused()
        assertEquals(ErrorAction.LOGOUT, s.mapAction(401, null, null))
    }

    @Test
    fun `retryFocused - 5xx allow RETRY`() {
        val s = BuiltInStrategies.retryFocused()
        assertEquals(ErrorAction.RETRY, s.mapAction(500, null, null))
        assertEquals(ErrorAction.RETRY, s.mapAction(503, null, null))
    }

    @Test
    fun `retryFocused - 408 and 429 allow RETRY`() {
        val s = BuiltInStrategies.retryFocused()
        assertEquals(ErrorAction.RETRY, s.mapAction(408, null, null))
        assertEquals(ErrorAction.RETRY, s.mapAction(429, null, null))
    }

    @Test
    fun `retryFocused - null code offline allows RETRY`() {
        val s = BuiltInStrategies.retryFocused()
        assertEquals(ErrorAction.RETRY, s.mapAction(null, null, null))
    }

    // ── ecommerce() ───────────────────────────────────────────────────────────

    @Test
    fun `ecommerce - 402 maps to OPEN_WEB with provided payment URL`() {
        val s = BuiltInStrategies.ecommerce(paymentUrl = "https://pay.example.com")
        assertEquals(ErrorAction.OPEN_WEB, s.mapAction(402, null, null))
        assertEquals("https://pay.example.com", s.mapActionData(402, null, null))
    }

    @Test
    fun `ecommerce - 402 with no URL has null actionData`() {
        val s = BuiltInStrategies.ecommerce()
        assertEquals(ErrorAction.OPEN_WEB, s.mapAction(402, null, null))
        assertNull(s.mapActionData(402, null, null))
    }

    @Test
    fun `ecommerce - 409 conflict maps to MEDIUM NONE`() {
        val s = BuiltInStrategies.ecommerce()
        assertEquals(ErrorSeverity.MEDIUM, s.mapSeverity(409, null, null))
        assertEquals(ErrorAction.NONE, s.mapAction(409, null, null))
    }

    @Test
    fun `ecommerce - 410 gone maps to MEDIUM NONE`() {
        val s = BuiltInStrategies.ecommerce()
        assertEquals(ErrorSeverity.MEDIUM, s.mapSeverity(410, null, null))
        assertEquals(ErrorAction.NONE, s.mapAction(410, null, null))
    }

    @Test
    fun `ecommerce - 5xx allow RETRY checkout may still succeed`() {
        val s = BuiltInStrategies.ecommerce()
        assertEquals(ErrorAction.RETRY, s.mapAction(500, null, null))
        assertEquals(ErrorAction.RETRY, s.mapAction(503, null, null))
    }

    // ── StringKeyMapper ───────────────────────────────────────────────────────

    @Test
    fun `StringKeyMapper IDENTITY returns key unchanged`() {
        val mapper = StringKeyMapper.IDENTITY
        assertEquals("error_server", mapper.map("error_server"))
        assertEquals("error_session_expired", mapper.map("error_session_expired"))
    }

    @Test
    fun `StringKeyMapper fromMap remaps known keys and passes through unknown`() {
        val mapper = StringKeyMapper.fromMap(
            mapOf("error_server" to "server_error_message")
        )
        assertEquals("server_error_message", mapper.map("error_server"))
        assertEquals("error_not_found", mapper.map("error_not_found"))
    }

    @Test
    fun `StringKeyMapper fromConfig remaps session expired key`() {
        val config = com.kmp.base.core.error.model.ErrorKeyConfig(
            sessionExpired = "auth_session_expired"
        )
        val mapper = StringKeyMapper.fromConfig(config)
        assertEquals("auth_session_expired", mapper.map("error_session_expired"))
    }

    // ── RuleBasedStrategy priority ────────────────────────────────────────────

    @Test
    fun `higher priority rule wins over lower priority rule`() {
        val strategy = RuleBasedStrategy.create {
            rule {
                whenExactly(401)
                severity(ErrorSeverity.LOW)
                action(ErrorAction.NONE)
                message("low_priority_key")
                priority(1)
            }
            rule {
                whenExactly(401)
                severity(ErrorSeverity.CRITICAL)
                action(ErrorAction.LOGOUT)
                message("high_priority_key")
                priority(100)
            }
        }
        assertEquals(ErrorSeverity.CRITICAL, strategy.mapSeverity(401, null, null))
        assertEquals("high_priority_key", strategy.mapMessageKey(401, null, null))
    }

    @Test
    fun `RuleBasedStrategy returns LOW and NONE when no rule matches`() {
        val strategy = RuleBasedStrategy.create {
            rule {
                whenExactly(404)
                severity(ErrorSeverity.MEDIUM)
                action(ErrorAction.NONE)
                message("not_found")
            }
        }
        assertEquals(ErrorSeverity.LOW, strategy.mapSeverity(500, null, null))
        assertEquals(ErrorAction.NONE, strategy.mapAction(500, null, null))
    }
}
