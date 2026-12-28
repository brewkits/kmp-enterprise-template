package com.kmp.base.core.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LogSanitizationTest {
    private val logger = SanitizedLogger()

    @Test
    fun `sanitization - sensitive headers are redacted`() {
        val input = "Authorization: Bearer my-secret-token"
        val expected = "Authorization: [REDACTED]"
        assertEquals(expected, logger.sanitizeMessage(input))
    }

    @Test
    fun `sanitization - JSON sensitive fields are redacted`() {
        val input = """{"username": "viet", "password": "mypassword123", "token": "abc-123"}"""
        val sanitized = logger.sanitizeMessage(input)

        assertTrue(sanitized.contains("\"username\": \"viet\""))
        assertTrue(sanitized.contains("\"password\": \"[REDACTED]\""))
        assertTrue(sanitized.contains("\"token\": \"[REDACTED]\""))
    }

    @Test
    fun `sanitization - URL encoded sensitive fields are redacted`() {
        val input = "grant_type=password&username=viet&password=secret_password"
        val expected = "grant_type=password&username=viet&password=[REDACTED]"
        assertEquals(expected, logger.sanitizeMessage(input))
    }

    @Test
    fun `sanitization - case insensitivity works`() {
        val input = """{"PASSWORD": "secret"}"""
        val sanitized = logger.sanitizeMessage(input)
        assertTrue(sanitized.contains("\"PASSWORD\": \"[REDACTED]\""))
    }

    @Test
    fun `sanitization - large log handling`() {
        val largeMessage = "A".repeat(200_000)
        val sanitized = logger.sanitizeMessage(largeMessage)

        assertTrue(sanitized.contains("[LOG TOO LARGE"))
        assertTrue(sanitized.contains("...[TRUNCATED]"))
    }
}
