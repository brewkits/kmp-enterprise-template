package com.kmp.base.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtValueArgument
import org.jetbrains.kotlin.psi.KtValueArgumentList

/**
 * Detects coroutine suspension calls made directly inside `execute { }` lambda bodies.
 *
 * These calls block the MVI intent queue and cause subsequent user interactions to stall.
 * Any slow or suspending operation must be moved to `launchEffect { }` instead.
 *
 * Bad:
 * ```kotlin
 * execute {
 *     delay(500)              // ❌ blocks the queue
 *     repository.fetch()      // ❌ blocks the queue (if suspend)
 *     flow.collect { ... }    // ❌ blocks the queue forever
 * }
 * ```
 *
 * Good:
 * ```kotlin
 * execute {
 *     reduce { copy(isLoading = true) }   // ✓ fast, atomic
 *     launchEffect {
 *         delay(500)                       // ✓ off the queue
 *         flow.collect { ... }            // ✓ off the queue
 *     }
 * }
 * ```
 */
class NoBlockingCallInExecuteRule(
    config: Config = Config.empty
) : Rule(config) {
    override val issue = Issue(
        id = "NoBlockingCallInExecute",
        severity = Severity.Performance,
        description = "Blocking/suspend call inside execute { } stalls the MVI intent queue. Move it to launchEffect { }.",
        debt = Debt.FIVE_MINS
    )

    // Well-known coroutine suspension calls that must not appear directly in execute { }.
    // Does not require type-resolution — covers the most common violations.
    private val blockedFunctions = setOf(
        "delay",
        "collect",
        "collectLatest",
        "collectIndexed",
        "await",
        "awaitAll",
        "first",
        "firstOrNull",
        "last",
        "lastOrNull",
        "single",
        "toList",
        "toSet",
        "withContext",
        "withTimeout",
        "withTimeoutOrNull",
        "receive",
        "send",
        "suspendCoroutine",
        "suspendCancellableCoroutine",
    )

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val name = expression.calleeExpression?.text ?: return
        if (name !in blockedFunctions) return
        if (isInsideExecuteButNotLaunchEffect(expression)) {
            report(
                CodeSmell(
                    issue,
                    Entity.from(expression),
                    "'$name()' inside execute { } blocks the MVI intent queue. Use launchEffect { } instead."
                )
            )
        }
    }

    /**
     * Walks up the PSI tree from [element]. Returns true if the nearest enclosing named
     * lambda call is `execute`. Returns false if a safe coroutine scope (`launchEffect`,
     * `launch`, `async`, `withContext`) is encountered first.
     */
    private fun isInsideExecuteButNotLaunchEffect(element: PsiElement): Boolean {
        var current: PsiElement? = element.parent
        while (current != null) {
            if (current is KtLambdaExpression) {
                val enclosingCallName = current.enclosingCallName()
                when (enclosingCallName) {
                    "execute" -> return true
                    "launchEffect", "launch", "async", "withContext", "runBlocking" -> return false
                    // Unknown lambda scope — keep walking up to find execute { }
                }
            }
            current = current.parent
        }
        return false
    }

    private fun KtLambdaExpression.enclosingCallName(): String? {
        val callExpr = when (val p = parent) {
            is KtLambdaArgument -> p.parent as? KtCallExpression
            is KtValueArgument -> (p.parent as? KtValueArgumentList)?.parent as? KtCallExpression
            else -> null
        }
        return callExpr?.calleeExpression?.text
    }
}
