package com.kmp.base

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the startup -> sign-in -> Market journey into a Baseline Profile.
 * Requires API 33+ or a rooted device:
 *   ./gradlew :benchmark:connectedBenchmarkAndroidTest \
 *     -Pandroid.testInstrumentationRunnerArguments.class=com.kmp.base.BaselineProfileGenerator
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun generate() =
        baselineProfileRule.collect(packageName = TARGET_PACKAGE, maxIterations = 3) {
            pressHome()
            startActivityAndWait()
            signInAndOpenMarket()
            device.findObject(By.res("market_list"))?.fling(Direction.DOWN)
            device.waitForIdle()
        }
}
