package com.kmp.base.core.common.auth

import kotlin.time.TimeSource

/**
 * A monotonic clock that keeps running while the device sleeps.
 *
 * [TimeSource.Monotonic] is built on `System.nanoTime()` on Android, which stops in deep sleep: a
 * phone left on a desk for an hour could measure only a few minutes and never lock the app.
 */
expect fun sleepAwareTimeSource(): TimeSource
