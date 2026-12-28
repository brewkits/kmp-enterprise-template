package com.kmp.base.diagnostics

import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IosCrashReportStoreTest {
    private val directory = NSTemporaryDirectory() + NSUUID().UUIDString
    private val store = IosCrashReportStore(directory)

    private fun report(
        id: String,
        time: Long,
        kind: String = "kotlin",
    ) = CrashReport(id, kind, "ios", "1.0.0", "1", "18.2", time, "Không đủ 100%", "at x")

    @Test
    fun reportsSurviveARestartOldestFirstUntilDeleted() {
        store.save(report("b", 2_000))
        store.save(report("a", 1_000))

        val reopened = IosCrashReportStore(directory)
        assertEquals(listOf(report("a", 1_000), report("b", 2_000)), reopened.all())
        reopened.delete("a")
        assertEquals(listOf("b"), store.all().map { it.id })
    }

    @Test
    fun aFullStoreDropsLoggedErrorsBeforeCrashes() {
        store.save(report("crash", 1_000))
        repeat(30) { store.save(report("e$it", 2_000L + it, NON_FATAL)) }

        val ids = store.all().map { it.id }
        assertEquals(20, ids.size)
        assertTrue("crash" in ids)
        assertTrue("e29" in ids)
        assertTrue("e0" !in ids)
    }
}
