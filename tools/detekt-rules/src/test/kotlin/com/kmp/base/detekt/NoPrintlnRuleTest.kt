package com.kmp.base.detekt

import io.gitlab.arturbosch.detekt.test.lint
import kotlin.test.Test
import kotlin.test.assertEquals

class NoPrintlnRuleTest {
    @Test
    fun `println and print are flagged`() {
        assertEquals(2, NoPrintlnRule().lint("fun a() { println(1); print(2) }").size)
    }

    @Test
    fun `the logger is not`() {
        assertEquals(0, NoPrintlnRule().lint("fun a() { AppLogger.d(\"T\", \"m\") }").size)
    }
}
