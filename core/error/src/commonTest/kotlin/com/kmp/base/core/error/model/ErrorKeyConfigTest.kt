package com.kmp.base.core.error.model

import kotlin.test.Test
import kotlin.test.assertEquals

class ErrorKeyConfigTest {
    private fun keysOf(config: ErrorKeyConfig): List<String> =
        config
            .toString()
            .substringAfter('(')
            .substringBeforeLast(')')
            .split(", ")
            .map { it.substringAfter('=') }

    @Test
    fun `a prefix is applied to every key`() {
        val plain = keysOf(ErrorKeyConfig())

        assertEquals(plain.map { "app.$it" }, keysOf(ErrorKeyConfig().withPrefix("app.")))
    }

    @Test
    fun `a suffix is applied to every key`() {
        val plain = keysOf(ErrorKeyConfig())

        assertEquals(plain.map { "${it}_v2" }, keysOf(ErrorKeyConfig().withSuffix("_v2")))
    }
}
