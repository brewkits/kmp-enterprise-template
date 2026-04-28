package com.kmp.base.detekt

import io.gitlab.arturbosch.detekt.test.lint
import kotlin.test.Test
import kotlin.test.assertEquals

class NoBlockingCallInExecuteRuleTest {
    private val rule = NoBlockingCallInExecuteRule()

    // ── Positive cases (should be flagged) ───────────────────────────────────

    @Test
    fun `delay directly inside execute is flagged`() {
        val code =
            """
            fun test() {
                execute {
                    delay(1000)
                }
            }
            """.trimIndent()
        assertEquals(1, rule.lint(code).size)
    }

    @Test
    fun `collect directly inside execute is flagged`() {
        val code =
            """
            fun test() {
                execute {
                    someFlow.collect { value -> println(value) }
                }
            }
            """.trimIndent()
        assertEquals(1, rule.lint(code).size)
    }

    @Test
    fun `await directly inside execute is flagged`() {
        val code =
            """
            fun test() {
                execute {
                    val result = deferred.await()
                }
            }
            """.trimIndent()
        assertEquals(1, rule.lint(code).size)
    }

    @Test
    fun `withContext directly inside execute is flagged`() {
        val code =
            """
            fun test() {
                execute {
                    withContext(Dispatchers.IO) { fetchData() }
                }
            }
            """.trimIndent()
        assertEquals(1, rule.lint(code).size)
    }

    @Test
    fun `multiple blocked calls inside execute are all flagged`() {
        val code =
            """
            fun test() {
                execute {
                    delay(500)
                    someFlow.collect { }
                }
            }
            """.trimIndent()
        assertEquals(2, rule.lint(code).size)
    }

    // ── Negative cases (should NOT be flagged) ───────────────────────────────

    @Test
    fun `delay inside launchEffect is not flagged`() {
        val code =
            """
            fun test() {
                execute {
                    launchEffect {
                        delay(1000)
                    }
                }
            }
            """.trimIndent()
        assertEquals(0, rule.lint(code).size)
    }

    @Test
    fun `collect inside launchEffect is not flagged`() {
        val code =
            """
            fun test() {
                execute {
                    launchEffect {
                        someFlow.collect { value -> println(value) }
                    }
                }
            }
            """.trimIndent()
        assertEquals(0, rule.lint(code).size)
    }

    @Test
    fun `delay outside execute is not flagged`() {
        val code =
            """
            suspend fun test() {
                delay(1000)
            }
            """.trimIndent()
        assertEquals(0, rule.lint(code).size)
    }

    @Test
    fun `delay inside launch (not execute) is not flagged`() {
        val code =
            """
            fun test() {
                launch {
                    delay(1000)
                }
            }
            """.trimIndent()
        assertEquals(0, rule.lint(code).size)
    }

    @Test
    fun `reduce inside execute is not flagged`() {
        val code =
            """
            fun test() {
                execute {
                    reduce { copy(isLoading = true) }
                }
            }
            """.trimIndent()
        assertEquals(0, rule.lint(code).size)
    }

    @Test
    fun `postSideEffect inside execute is not flagged`() {
        val code =
            """
            fun test() {
                execute {
                    postSideEffect(MySideEffect.Navigate)
                }
            }
            """.trimIndent()
        assertEquals(0, rule.lint(code).size)
    }
}
