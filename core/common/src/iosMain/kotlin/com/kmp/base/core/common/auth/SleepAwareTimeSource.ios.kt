package com.kmp.base.core.common.auth

import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit
import kotlin.time.TimeSource
import platform.posix.CLOCK_MONOTONIC
import platform.posix.clock_gettime_nsec_np

// On Apple platforms CLOCK_MONOTONIC advances during sleep; CLOCK_UPTIME_RAW does not.
private object ContinuousClock : AbstractLongTimeSource(DurationUnit.NANOSECONDS) {
    override fun read(): Long = clock_gettime_nsec_np(CLOCK_MONOTONIC.toUInt()).toLong()
}

actual fun sleepAwareTimeSource(): TimeSource = ContinuousClock
