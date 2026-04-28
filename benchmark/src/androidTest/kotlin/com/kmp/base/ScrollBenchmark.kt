package com.kmp.base

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScrollBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun scrollCompilationNone() = scroll(CompilationMode.None)

    @Test
    fun scrollCompilationBaselineProfiles() = scroll(CompilationMode.Partial())

    private fun scroll(compilationMode: CompilationMode) =
        benchmarkRule.measureRepeated(
            packageName = "com.kmp.base",
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilationMode,
            startupMode = StartupMode.WARM,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait()

                // Login if necessary or navigate to Home
                val loginButton = device.findObject(By.res("login_button"))
                if (loginButton != null) {
                    device.findObject(By.res("email_field")).text = "demo@example.com"
                    device.findObject(By.res("password_field")).text = "password"
                    loginButton.click()
                    device.wait(Until.hasObject(By.res("conversation_list")), 5000)
                }
            }
        ) {
            val list = device.findObject(By.res("conversation_list"))

            // Setting gesture margins to avoid system bars
            list.setGestureMargin(device.displayWidth / 5)

            // Scroll down and up
            list.fling(Direction.DOWN)
            device.waitForIdle()
            list.fling(Direction.UP)
            device.waitForIdle()
        }
}
