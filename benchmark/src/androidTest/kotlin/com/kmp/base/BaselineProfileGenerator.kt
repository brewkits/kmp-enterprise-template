package com.kmp.base

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun generate() =
        baselineProfileRule.collect(
            packageName = "com.kmp.base",
            maxIterations = 3
        ) {
            pressHome()
            startActivityAndWait()

            // Đợi màn hình Login hiển thị
            device.wait(Until.hasObject(By.res("email_field")), 5000)

            // Login flow
            device.findObject(By.res("email_field")).text = "demo@example.com"
            device.findObject(By.res("password_field")).text = "password"
            device.findObject(By.res("login_button")).click()

            // Đợi màn hình Home
            device.wait(Until.hasObject(By.res("home_page")), 5000)
        }
}
