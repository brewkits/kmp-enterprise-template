package com.kmp.base.core.common.util

import io.kotest.property.Arb
import io.kotest.property.arbitrary.string
import io.kotest.property.arbitrary.of
import io.kotest.property.arbitrary.Codepoint
import io.kotest.property.arbitrary.az
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Property-based tests for [ValidateUtil].
 *
 * These tests use randomized input generation to find edge cases that hand-picked
 * example tests miss. Rule of thumb: if a function accepts a String, run Arb.string against it.
 */
class ValidateUtilPropertyTest {
    @Test
    fun `isValidEmail never throws on arbitrary input`() =
        runTest {
            checkAll(Arb.string(0, 512)) { input ->
                // Must never throw — all input is valid from a "does not crash" perspective
                runCatching { ValidateUtil.isValidEmail(input) }
                    .onFailure { throw AssertionError("isValidEmail crashed on input: '$input'", it) }
            }
        }

    @Test
    fun `isValidEmail returns false for blank strings`() =
        runTest {
            checkAll(Arb.of("", " ", "  ", "\t", "\n")) { input ->
                assertFalse(ValidateUtil.isValidEmail(input), "Expected false for blank: '$input'")
            }
        }

    @Test
    fun `isValidEmail returns false for strings without at symbol`() =
        runTest {
            // Generate strings guaranteed to have no '@'
            checkAll(Arb.string(1..100, Codepoint.az())) { input ->
                assertFalse(ValidateUtil.isValidEmail(input), "Expected false for no-@: '$input'")
            }
        }

    @Test
    fun `isValidEmail returns true for well-formed addresses`() =
        runTest {
            val valid = listOf(
                "user@example.com",
                "user.name+tag@subdomain.example.co.uk",
                "123@numbers.io",
                "a@b.co",
            )
            checkAll(Arb.of(valid)) { email ->
                assertTrue(ValidateUtil.isValidEmail(email), "Expected true for valid: '$email'")
            }
        }

    @Test
    fun `isValidEmail is consistent — same input always same result`() =
        runTest {
            checkAll(iterations = 50, Arb.string(0, 100)) { input ->
                val first = ValidateUtil.isValidEmail(input)
                val second = ValidateUtil.isValidEmail(input)
                assertTrue(first == second, "Non-deterministic result for: '$input'")
            }
        }
}
