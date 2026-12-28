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
                // The whole rule set's config: each rule looks up its own entry in it. Handing it
                // the entry itself makes the lookup fail, and detekt then treats the rule as off.
                NoBlockingCallInExecuteRule(config),
                NoHostKoinInMiniAppRule(config),
                NoPrintlnRule(config)
            )
        )
}
