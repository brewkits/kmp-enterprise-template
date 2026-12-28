package com.kmp.base.core.common.cleanup

import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What logging out clears. One module failing must not leave the others' data for the next user. */
class GlobalCleanupRegistryTest {
    private val cleared = mutableListOf<String>()

    @BeforeTest
    @AfterTest
    fun reset() = GlobalCleanupRegistry.reset()

    @Test
    fun `a module that fails does not stop the ones after it`() =
        runTest {
            GlobalCleanupRegistry.register("wallet") { cleared += "wallet" }
            GlobalCleanupRegistry.register("chat") { error("disk full") }
            GlobalCleanupRegistry.register("user") { cleared += "user" }

            GlobalCleanupRegistry.runAll()

            assertEquals(listOf("wallet", "user"), cleared)
        }

    @Test
    fun `a module registered again runs once and not at all once removed`() =
        runTest {
            GlobalCleanupRegistry.register("wallet") { cleared += "old" }
            GlobalCleanupRegistry.register("wallet") { cleared += "new" }
            GlobalCleanupRegistry.runAll()
            assertEquals(listOf("new"), cleared)

            GlobalCleanupRegistry.unregister("wallet")
            GlobalCleanupRegistry.runAll()
            assertEquals(listOf("new"), cleared)
        }
}
