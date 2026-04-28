package com.kmp.base.core.network

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SanitizedLoggerTest {
    @Test
    internal fun `sanitizes password in JSON`() {
        val logger = SanitizedLogger()
        val message = """{"password": "secret123", "username": "john"}"""

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("\"password\": \"[REDACTED]\""))
        assertTrue(result.contains("\"username\": \"john\""))
    }

    @Test
    internal fun `sanitizes accessToken in JSON`() {
        val logger = SanitizedLogger()
        val message = """{"accessToken": "eyJhbGc...", "userId": 123}"""

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("\"accessToken\": \"[REDACTED]\""))
        assertTrue(result.contains("\"userId\": 123"))
    }

    @Test
    internal fun `sanitizes multiple sensitive fields`() {
        val logger = SanitizedLogger()
        val message =
            """
            {
                "password": "pass123",
                "accessToken": "token_abc",
                "refreshToken": "refresh_xyz",
                "apiKey": "sk_live_123"
            }
            """.trimIndent()

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("\"password\": \"[REDACTED]\""))
        assertTrue(result.contains("\"accessToken\": \"[REDACTED]\""))
        assertTrue(result.contains("\"refreshToken\": \"[REDACTED]\""))
        assertTrue(result.contains("\"apiKey\": \"[REDACTED]\""))
    }

    @Test
    internal fun `sanitizes Authorization header`() {
        val logger = SanitizedLogger()
        val message = "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("Authorization: [REDACTED]"))
        assertFalse(result.contains("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"))
    }

    @Test
    internal fun `sanitizes Cookie header`() {
        val logger = SanitizedLogger()
        val message = "Cookie: session=abc123; user_id=456"

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("Cookie: [REDACTED]"))
        assertFalse(result.contains("session=abc123"))
    }

    @Test
    internal fun `handles case-insensitive field names`() {
        val logger = SanitizedLogger()
        val message = """{"Password": "secret", "PASSWORD": "another", "pAsSwOrD": "third"}"""

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("\"Password\": \"[REDACTED]\""))
        assertTrue(result.contains("\"PASSWORD\": \"[REDACTED]\""))
        assertTrue(result.contains("\"pAsSwOrD\": \"[REDACTED]\""))
    }

    @Test
    internal fun `sanitizes PIN and OTP fields`() {
        val logger = SanitizedLogger()
        val message = """{"pin": "1234", "otp": "567890", "mpin": "9876"}"""

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("\"pin\": \"[REDACTED]\""))
        assertTrue(result.contains("\"otp\": \"[REDACTED]\""))
        assertTrue(result.contains("\"mpin\": \"[REDACTED]\""))
    }

    @Test
    internal fun `sanitizes credit card information`() {
        val logger = SanitizedLogger()
        val message =
            """
            {
                "cardNumber": "4111111111111111",
                "cvv": "123",
                "expiryDate": "12/25"
            }
            """.trimIndent()

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("\"cardNumber\": \"[REDACTED]\""))
        assertTrue(result.contains("\"cvv\": \"[REDACTED]\""))
        assertTrue(result.contains("\"expiryDate\": \"[REDACTED]\""))
    }

    @Test
    internal fun `accepts additional custom sensitive keys`() {
        val logger = SanitizedLogger(
            additionalSensitiveKeys = setOf("customSecret", "internalId")
        )
        val message =
            """
            {
                "customSecret": "value1",
                "internalId": "value2",
                "publicField": "value3"
            }
            """.trimIndent()

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("\"customSecret\": \"[REDACTED]\""))
        assertTrue(result.contains("\"internalId\": \"[REDACTED]\""))
        assertTrue(result.contains("\"publicField\": \"value3\""))
    }

    @Test
    internal fun `skips sanitization for very large logs`() {
        val logger = SanitizedLogger(maxLogSize = 100) // Small limit for testing
        val largeMessage = "x".repeat(200) // 200 chars > 100 limit

        val result = logger.sanitizeMessage(largeMessage)

        assertContains(result, "[LOG TOO LARGE")
        assertContains(result, "200 chars")
    }

    @Test
    internal fun `skips sanitization for logs without sensitive data`() {
        val logger = SanitizedLogger()
        val safeMessage = """{"userId": 123, "status": "active", "role": "user"}"""

        val result = logger.sanitizeMessage(safeMessage)

        // Should return unchanged (no sensitive patterns)
        assertTrue(result == safeMessage)
    }

    @Test
    internal fun `preserves non-sensitive data in complex JSON`() {
        val logger = SanitizedLogger()
        val message =
            """
            {
                "user": {
                    "id": 123,
                    "name": "John Doe",
                    "email": "john@example.com",
                    "password": "secret123"
                },
                "metadata": {
                    "timestamp": "2026-02-11T12:00:00Z",
                    "apiKey": "sk_live_123"
                }
            }
            """.trimIndent()

        val result = logger.sanitizeMessage(message)

        // Sensitive data redacted
        assertTrue(result.contains("\"password\": \"[REDACTED]\""))
        assertTrue(result.contains("\"apiKey\": \"[REDACTED]\""))

        // Non-sensitive data preserved
        assertTrue(result.contains("\"id\": 123"))
        assertTrue(result.contains("\"name\": \"John Doe\""))
        assertTrue(result.contains("\"timestamp\": \"2026-02-11T12:00:00Z\""))
    }

    @Test
    internal fun `sanitizes sensitive fields in multipart form data`() {
        val logger = SanitizedLogger()
        val message =
            """
            --boundary
            Content-Disposition: form-data; name="password"

            secretPassword123
            --boundary
            Content-Disposition: form-data; name="username"

            john_doe
            --boundary--
            """.trimIndent()

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("name=\"password\""))
        assertTrue(result.contains("[REDACTED]"))
        assertFalse(result.contains("secretPassword123"))
        assertTrue(result.contains("john_doe"))
    }

    @Test
    internal fun `redacts binary content in multipart messages`() {
        val logger = SanitizedLogger()
        val message =
            """
            --boundary
            Content-Disposition: form-data; name="passport_copy"; filename="passport.jpg"
            Content-Type: image/jpeg

             JFIF  (Binary data that could contain EXIF PII)
            --boundary--
            """.trimIndent()

        val result = logger.sanitizeMessage(message)

        assertTrue(result.contains("Content-Type: image/jpeg"))
        assertTrue(result.contains("[BINARY CONTENT -"))
        assertFalse(result.contains("JFIF"))
    }
}
