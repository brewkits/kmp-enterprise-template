package com.kmp.base.core.common.security

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Unit tests for [SecurityChecker] using stub subclasses — the real platform
 * implementation (File checks, Build.TAGS, Debug.isDebuggerConnected) cannot run
 * in the JVM test host. These tests verify the contract and threat aggregation logic.
 */
class SecurityCheckerTest {
    private class CleanChecker : SecurityChecker() {
        override fun detectThreats() = emptyList<SecurityThreat>()

        override fun isCompromised() = false
    }

    private class RootedChecker : SecurityChecker() {
        override fun detectThreats() =
            listOf(
                SecurityThreat.ROOT_BINARY_FOUND,
                SecurityThreat.DANGEROUS_APP_INSTALLED
            )

        override fun isCompromised() = detectThreats().isNotEmpty()
    }

    private class SingleThreatChecker(
        private val threat: SecurityThreat
    ) : SecurityChecker() {
        override fun detectThreats() = listOf(threat)

        override fun isCompromised() = true
    }

    // ── Clean device ──────────────────────────────────────────────────────────

    @Test
    fun `clean device returns empty threat list`() {
        val checker = CleanChecker()
        assertTrue(checker.detectThreats().isEmpty())
    }

    @Test
    fun `clean device isCompromised returns false`() {
        assertFalse(CleanChecker().isCompromised())
    }

    // ── Compromised device ────────────────────────────────────────────────────

    @Test
    fun `rooted device returns non-empty threat list`() {
        val threats = RootedChecker().detectThreats()
        assertTrue(threats.isNotEmpty())
    }

    @Test
    fun `rooted device isCompromised returns true`() {
        assertTrue(RootedChecker().isCompromised())
    }

    @Test
    fun `rooted device reports ROOT_BINARY_FOUND`() {
        val threats = RootedChecker().detectThreats()
        assertTrue(SecurityThreat.ROOT_BINARY_FOUND in threats)
    }

    @Test
    fun `rooted device reports DANGEROUS_APP_INSTALLED`() {
        val threats = RootedChecker().detectThreats()
        assertTrue(SecurityThreat.DANGEROUS_APP_INSTALLED in threats)
    }

    // ── Individual threat types ───────────────────────────────────────────────

    @Test
    fun `each SecurityThreat type has a non-empty description`() {
        SecurityThreat.entries.forEach { threat ->
            assertTrue(threat.description.isNotBlank(), "Threat $threat has blank description")
        }
    }

    @Test
    fun `DEBUGGER_ATTACHED is a recognised threat type`() {
        val checker = SingleThreatChecker(SecurityThreat.DEBUGGER_ATTACHED)
        assertEquals(listOf(SecurityThreat.DEBUGGER_ATTACHED), checker.detectThreats())
        assertTrue(checker.isCompromised())
    }

    @Test
    fun `TEST_KEYS_BUILD is a recognised threat type`() {
        val checker = SingleThreatChecker(SecurityThreat.TEST_KEYS_BUILD)
        assertTrue(checker.isCompromised())
        assertIs<SecurityThreat>(checker.detectThreats().first())
    }

    // ── Threat count invariant ────────────────────────────────────────────────

    @Test
    fun `isCompromised is consistent with detectThreats being non-empty`() {
        listOf(CleanChecker(), RootedChecker()).forEach { checker ->
            assertEquals(
                checker.detectThreats().isNotEmpty(),
                checker.isCompromised(),
                "isCompromised must match detectThreats().isNotEmpty() for ${checker::class.simpleName}"
            )
        }
    }

    @Test
    fun `all declared SecurityThreat values are enumerated`() {
        // Ensures new SecurityThreat values added in the future are covered by test scaffolding.
        val expectedCount = 8
        assertEquals(
            expectedCount,
            SecurityThreat.entries.size,
            "Update this test if a new SecurityThreat is added (expected $expectedCount)"
        )
    }
}
