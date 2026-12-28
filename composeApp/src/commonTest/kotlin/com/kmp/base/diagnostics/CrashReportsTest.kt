package com.kmp.base.diagnostics

import com.kmp.base.core.common.privacy.ConsentChoices
import com.kmp.base.core.common.privacy.InMemoryPrivacyConsent
import com.kmp.base.core.logger.AppLogLevel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CrashReportsTest {
    private class MemoryStore : CrashReportStore {
        val reports = mutableListOf<CrashReport>()

        override fun save(report: CrashReport) {
            reports += report
        }

        override fun all() = reports.toList()

        override fun delete(id: String) {
            reports.removeAll { it.id == id }
        }
    }

    private val store = MemoryStore()
    private val recorder = CrashRecorder(store, "ios", "1.0.0", "7", "18.2", nowMillis = { 5L })
    private val consent = InMemoryPrivacyConsent()
    private val sent = mutableListOf<CrashReport>()

    @Test
    fun reportsCarryTheBuildButNoPersonalData() {
        recorder.record("kotlin", "no user ava@example.com", "at login token=abc123")

        val report = store.reports.single()
        assertEquals("1.0.0 7 ios 18.2", with(report) { "$appVersion $buildNumber $platform $osVersion" })
        assertFalse("ava@example.com" in report.message)
        assertFalse("abc123" in report.stackTrace)
    }

    @Test
    fun onlyErrorsWithAnExceptionAreRecordedAsNonFatal() {
        val tree = NonFatalTree(recorder)
        assertFalse(tree.log(AppLogLevel.WARNING, "T", "slow", IllegalStateException()))
        assertFalse(tree.log(AppLogLevel.ERROR, "T", "no exception", null))
        assertTrue(tree.log(AppLogLevel.ERROR, "T", "broken", IllegalStateException("x")))
        assertEquals("nonfatal" to "[T] broken", store.reports.single().let { it.kind to it.message })
    }

    @Test
    fun nothingIsSentBeforeTheUserAllowsIt() =
        runTest {
            recorder.record("kotlin", "a", "")
            backgroundUploader { true }
            runCurrent()
            assertEquals(1, store.reports.size)
            assertTrue(sent.isEmpty())

            consent.update(ConsentChoices(crashReports = true, decided = true))
            runCurrent()
            assertEquals(listOf("a"), sent.map { it.message })
            assertTrue(store.reports.isEmpty())
        }

    @Test
    fun refusingDeletesWhatWasWaiting() =
        runTest {
            recorder.record("kotlin", "a", "")
            backgroundUploader { true }
            consent.update(ConsentChoices(decided = true))
            runCurrent()
            assertTrue(store.reports.isEmpty())
            assertTrue(sent.isEmpty())
        }

    @Test
    fun aFailedSendKeepsTheReports() =
        runTest {
            recorder.record("kotlin", "a", "")
            recorder.record("kotlin", "b", "")
            consent.update(ConsentChoices(crashReports = true, decided = true))
            backgroundUploader { it.message == "a" }
            runCurrent()
            assertEquals(listOf("b"), store.reports.map { it.message })
        }

    private fun TestScope.backgroundUploader(accept: (CrashReport) -> Boolean) {
        val uploader = CrashReportUploader(store, consent) {
            sent += it
            accept(it)
        }
        backgroundScope.launch { uploader.run() }
    }
}
