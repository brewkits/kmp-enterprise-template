package com.kmp.base.detekt

import io.gitlab.arturbosch.detekt.test.lint
import kotlin.test.Test
import kotlin.test.assertEquals

class NoHostKoinInMiniAppRuleTest {
    private fun findings(code: String) = NoHostKoinInMiniAppRule().lint(code).size

    @Test
    fun `the global Koin context is reported however it is named`() {
        assertEquals(1, findings("fun a() = org.koin.mp.KoinPlatform.getKoin()"))
        assertEquals(1, findings("fun a() = KoinPlatformTools.defaultContext().get()"))
        assertEquals(1, findings("class A : KoinComponent"))
    }

    @Test
    fun `its own scope and the bridge are fine`() {
        assertEquals(0, findings("fun a(scope: Scope) = scope.get<MiniAppBridge>()"))
    }
}
