package com.kmp.base.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCallExpression

/**
 * `print`/`println` write to the device log in release builds too, unredacted. `AppLogger` drops
 * debug messages there and redacts personal data from the rest.
 */
class NoPrintlnRule(
    config: Config = Config.empty
) : Rule(config) {
    override val issue = Issue(
        id = "NoPrintln",
        severity = Severity.Security,
        description = "println writes to the device log in release builds, unredacted. Use AppLogger.",
        debt = Debt.FIVE_MINS
    )

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val name = expression.calleeExpression?.text
        if (name == "println" || name == "print") {
            report(CodeSmell(issue, Entity.from(expression), "'$name' reaches the release log. Use AppLogger."))
        }
    }
}
