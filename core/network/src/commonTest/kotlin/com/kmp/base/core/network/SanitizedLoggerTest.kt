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

    // ── Gaps found in review: real-world key spellings leaked verbatim ──────────────────────

    @Test
    internal fun `redacts OAuth snake_case token fields`() {
        val logger = SanitizedLogger()
        val body =
            """{"access_token":"AT-123","refresh_token":"RT-456",""" +
                """"id_token":"ID-789","token_type":"Bearer"}"""

        val result = logger.sanitizeMessage(body)

        listOf("AT-123", "RT-456", "ID-789").forEach { assertFalse(it in result, "leaked $it: $result") }
        assertContains(result, "Bearer", message = "token_type is not a secret and must stay readable")
    }

    @Test
    internal fun `redacts compound password and secret field names`() {
        val logger = SanitizedLogger()
        val body =
            """{"currentPassword":"old-pw","newPassword":"new-pw",""" +
                """"client_secret":"cs-1","totpSecret":"JBSWY3DP"}"""

        val result = logger.sanitizeMessage(body)

        listOf("old-pw", "new-pw", "cs-1", "JBSWY3DP").forEach { assertFalse(it in result, "leaked $it: $result") }
    }

    @Test
    internal fun `redacts snake_case keys in form bodies`() {
        val logger = SanitizedLogger()

        val result = logger.sanitizeMessage("grant_type=refresh_token&refresh_token=RT-456&client_secret=cs-1")

        assertFalse("RT-456" in result, result)
        assertFalse("cs-1" in result, result)
        assertContains(result, "grant_type=refresh_token", message = "non-secret params stay readable")
    }

    @Test
    internal fun `redacts proxy authorization and device id headers`() {
        val logger = SanitizedLogger()

        val result = logger.sanitizeMessage("Proxy-Authorization: Basic dXNlcjpwYXNz\nX-Device-ID: device-abc")

        assertFalse("dXNlcjpwYXNz" in result, result)
        assertFalse("device-abc" in result, result)
    }

    @Test
    internal fun `the head kept from an oversized log is still sanitised`() {
        val logger = SanitizedLogger(maxLogSize = 100)
        val large = """{"password":"hunter2"}""" + "x".repeat(200)

        val result = logger.sanitizeMessage(large)

        assertContains(result, "[LOG TOO LARGE")
        assertFalse("hunter2" in result, "the first 1000 chars used to be emitted unsanitised: $result")
    }

    @Test
    internal fun `keys that merely contain a short secret word are left alone`() {
        val logger = SanitizedLogger()
        val body = """{"shipping":"express","opinion":"good","tokenType":"Bearer"}"""

        assertTrue(logger.sanitizeMessage(body) == body)
    }

    @Test
    internal fun `redacts an object or array held by a sensitive key`() {
        val logger = SanitizedLogger()
        val message = """{"cardNumber": {"pan": "4111111111111111", "exp": "12/30"}, "token": ["a1", "b2"], "id": 7}"""

        val result = logger.sanitizeMessage(message)

        assertFalse(result.contains("4111111111111111"))
        assertFalse(result.contains("a1"))
        assertTrue(result.contains("\"id\": 7"))
    }
}
