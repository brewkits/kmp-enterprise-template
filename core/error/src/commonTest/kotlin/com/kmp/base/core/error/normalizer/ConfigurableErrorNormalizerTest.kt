package com.kmp.base.core.error.normalizer

import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ErrorSeverity
import com.kmp.base.core.error.strategy.BuiltInStrategies
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ConfigurableErrorNormalizerTest {
    private val normalizer = ConfigurableErrorNormalizer()

    // ── Standard strategy HTTP mappings ───────────────────────────────────────

    @Test
    fun `401 maps to CRITICAL severity and LOGOUT action`() {
        val result = normalizer.normalize(httpStatusCode = 401, apiError = null, throwable = null)
        assertEquals(ErrorSeverity.CRITICAL, result.severity)
        assertEquals(ErrorAction.LOGOUT, result.action)
    }

    @Test
    fun `403 maps to CRITICAL severity and LOGOUT action`() {
        val result = normalizer.normalize(httpStatusCode = 403, apiError = null, throwable = null)
        assertEquals(ErrorSeverity.CRITICAL, result.severity)
        assertEquals(ErrorAction.LOGOUT, result.action)
    }

    @Test
    fun `503 maps to LOW severity and RETRY action`() {
        val result = normalizer.normalize(httpStatusCode = 503, apiError = null, throwable = null)
        assertEquals(ErrorSeverity.LOW, result.severity)
        assertEquals(ErrorAction.RETRY, result.action)
    }

    @Test
    fun `500 maps to HIGH severity and NONE action`() {
        val result = normalizer.normalize(httpStatusCode = 500, apiError = null, throwable = null)
        assertEquals(ErrorSeverity.HIGH, result.severity)
        assertEquals(ErrorAction.NONE, result.action)
    }

    @Test
    fun `404 maps to MEDIUM severity and NONE action`() {
        val result = normalizer.normalize(httpStatusCode = 404, apiError = null, throwable = null)
        assertEquals(ErrorSeverity.MEDIUM, result.severity)
        assertEquals(ErrorAction.NONE, result.action)
    }

    @Test
    fun `400 maps to LOW severity and NONE action`() {
        val result = normalizer.normalize(httpStatusCode = 400, apiError = null, throwable = null)
        assertEquals(ErrorSeverity.LOW, result.severity)
        assertEquals(ErrorAction.NONE, result.action)
    }

    @Test
    fun `null http code network error maps to MEDIUM severity and RETRY action`() {
        val result = normalizer.normalize(httpStatusCode = null, apiError = null, throwable = null)
        assertEquals(ErrorSeverity.MEDIUM, result.severity)
        assertEquals(ErrorAction.RETRY, result.action)
    }

    // ── messageKey fallback ───────────────────────────────────────────────────

    @Test
    fun `messageKey is never null after normalization`() {
        val result = normalizer.normalize(httpStatusCode = 999, apiError = null, throwable = null)
        assertNotNull(result.messageKey)
    }

    @Test
    fun `messageKey falls back to GENERIC when strategy returns null`() {
        val result = normalizer.normalize(httpStatusCode = 999, apiError = null, throwable = null)
        assertNotNull(result.messageKey)
        assertTrue(result.messageKey.isNotBlank())
    }

    // ── Level 1 backend (HTTP code only) ─────────────────────────────────────

    @Test
    fun `Level 1 backend - strategy fills severity and action from HTTP code`() {
        val apiError = ApiError(code = "401")
        val result = normalizer.normalize(httpStatusCode = 401, apiError = apiError, throwable = null)
        assertEquals(ErrorSeverity.CRITICAL, result.severity)
        assertEquals(ErrorAction.LOGOUT, result.action)
    }

    // ── Level 2 backend (code + messageKey) ──────────────────────────────────

    @Test
    fun `Level 2 backend - backend messageKey is preserved`() {
        val apiError = ApiError(code = "401", messageKey = "custom_session_expired")
        val result = normalizer.normalize(httpStatusCode = 401, apiError = apiError, throwable = null)
        assertEquals("custom_session_expired", result.messageKey)
        assertEquals(ErrorAction.LOGOUT, result.action)
    }

    // ── Level 3 backend (full control) ───────────────────────────────────────

    @Test
    fun `Level 3 backend - explicit LOW severity from backend is preserved not overridden`() {
        val apiError = ApiError(
            code = "1001",
            messageKey = "promo_expired",
            severity = ErrorSeverity.LOW,
            action = ErrorAction.NONE,
        )
        val result = normalizer.normalize(httpStatusCode = 200, apiError = apiError, throwable = null)
        assertEquals(ErrorSeverity.LOW, result.severity)
        assertEquals(ErrorAction.NONE, result.action)
    }

    @Test
    fun `Level 3 backend - explicit action from backend is preserved`() {
        val apiError = ApiError(
            code = "402",
            severity = ErrorSeverity.MEDIUM,
            action = ErrorAction.OPEN_WEB,
            actionData = "https://pay.example.com",
        )
        val result = normalizer.normalize(httpStatusCode = 402, apiError = apiError, throwable = null)
        assertEquals(ErrorAction.OPEN_WEB, result.action)
        assertEquals("https://pay.example.com", result.actionData)
    }

    @Test
    fun `Level 3 backend - strategy actionData used as fallback when backend omits it`() {
        val normalizer = ConfigurableErrorNormalizer(
            strategy = BuiltInStrategies.ecommerce(paymentUrl = "https://default-pay.example.com")
        )
        val apiError = ApiError(code = "402", action = ErrorAction.OPEN_WEB)
        val result = normalizer.normalize(httpStatusCode = 402, apiError = apiError, throwable = null)
        assertEquals("https://default-pay.example.com", result.actionData)
    }

    // ── Exception mapping ─────────────────────────────────────────────────────

    @Test
    fun `serialization exception maps to MEDIUM severity`() {
        val ex = kotlinx.serialization.MissingFieldException(listOf("field"), "Field missing")
        val result = normalizer.normalize(httpStatusCode = null, apiError = null, throwable = ex)
        assertEquals(ErrorSeverity.MEDIUM, result.severity)
    }

    // ── Single allocation guarantee ───────────────────────────────────────────

    @Test
    fun `normalize returns same code field from source apiError`() {
        val apiError = ApiError(code = "BIZ_001", messageKey = "business_error")
        val result = normalizer.normalize(httpStatusCode = 200, apiError = apiError, throwable = null)
        assertEquals("BIZ_001", result.code)
    }
}
