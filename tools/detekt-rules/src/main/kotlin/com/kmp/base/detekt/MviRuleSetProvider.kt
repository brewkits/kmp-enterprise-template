package com.kmp.base.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

class MviRuleSetProvider : RuleSetProvider {
    override val ruleSetId: String = "mvi-rules"

    override fun instance(config: Config): RuleSet =
        RuleSet(
            ruleSetId,
            listOf(
                NoBlockingCallInExecuteRule(config.subConfig("NoBlockingCallInExecute"))
            )
        )
}
