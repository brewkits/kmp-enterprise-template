package com.kmp.base.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtSimpleNameExpression

/**
 * A mini-app runs in the host's process, so nothing at runtime stops it from asking Koin for its
 * global context and, through it, any host service. Its own Koin (`scope`, `koinInject()`) holds
 * only what it was given. Applied to `mini_apps/` in config/detekt.yml.
 */
class NoHostKoinInMiniAppRule(
    config: Config = Config.empty
) : Rule(config) {
    override val issue = Issue(
        id = "NoHostKoinInMiniApp",
        severity = Severity.Security,
        description = "A mini-app must not reach the host's Koin. Use its own scope or MiniAppBridge.",
        debt = Debt.TWENTY_MINS
    )

    private val hostAccess = setOf("KoinPlatform", "KoinPlatformTools", "GlobalContext", "KoinComponent")

    // Names, not imports: a fully qualified use needs no import.
    override fun visitSimpleNameExpression(expression: KtSimpleNameExpression) {
        super.visitSimpleNameExpression(expression)
        val name = expression.getReferencedName()
        if (name in hostAccess) {
            report(CodeSmell(issue, Entity.from(expression), "'$name' reaches the host's Koin from a mini-app."))
        }
    }
}
