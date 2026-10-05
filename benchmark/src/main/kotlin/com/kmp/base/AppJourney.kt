package com.kmp.base

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

internal const val TARGET_PACKAGE = "com.kmp.base"

private const val UI_TIMEOUT_MS = 10_000L

/**
 * Signs in with the demo account the login screen pre-fills (the benchmark build talks to the
 * offline demo backend) and waits for the Market list. Selectors are Compose testTags, exposed
 * as resource ids by MainActivity (testTagsAsResourceId).
 */
internal fun MacrobenchmarkScope.signInAndOpenMarket() {
    device.wait(Until.hasObject(By.res("login_button")), UI_TIMEOUT_MS)
    device.findObject(By.res("login_button"))?.click()
    check(device.wait(Until.hasObject(By.res("market_list")), UI_TIMEOUT_MS)) {
        "Market list did not appear after signing in"
    }
}
