package com.kmp.base.detekt

import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.test.yamlConfigFromContent
import kotlin.test.Test
import kotlin.test.assertEquals

class MviRuleSetProviderTest {
    @Test
    fun `a rule switched on in the config file is on`() {
        val config = yamlConfigFromContent(
            """
            mvi-rules:
              NoBlockingCallInExecute:
                active: true
              NoHostKoinInMiniApp:
                active: true
              NoPrintln:
                active: true
            """.trimIndent()
        ).subConfig("mvi-rules")
        val rules = MviRuleSetProvider().instance(config).rules.map { it as Rule }

        val expected = listOf("NoBlockingCallInExecute", "NoHostKoinInMiniApp", "NoPrintln")
        assertEquals(expected, rules.filter { it.active }.map { it.ruleId })
    }
}
