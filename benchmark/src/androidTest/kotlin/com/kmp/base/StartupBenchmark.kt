package com.kmp.base

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    /**
     * Cold startup with no AOT compilation — worst-case baseline.
     * Target: timeToInitialDisplayMs P50 < 500ms on mid-range hardware.
     */
    @Test
    fun startupCold() =
        benchmarkRule.measureRepeated(
            packageName = "com.kmp.base",
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.None(),
            startupMode = StartupMode.COLD,
            iterations = 5,
        ) {
            startActivityAndWait()
        }

    /**
     * Cold startup with baseline profile applied.
     * Expected to be significantly faster than [startupCold].
     */
    @Test
    fun startupColdWithBaselineProfile() =
        benchmarkRule.measureRepeated(
            packageName = "com.kmp.base",
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.Partial(),
            startupMode = StartupMode.COLD,
            iterations = 5,
        ) {
            startActivityAndWait()
        }

    /**
     * Warm startup — app process already alive, activity re-created.
     */
    @Test
    fun startupWarm() =
        benchmarkRule.measureRepeated(
            packageName = "com.kmp.base",
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.Partial(),
            startupMode = StartupMode.WARM,
            iterations = 5,
        ) {
            startActivityAndWait()
        }
}
