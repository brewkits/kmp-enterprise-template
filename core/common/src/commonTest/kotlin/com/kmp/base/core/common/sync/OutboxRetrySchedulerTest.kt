package com.kmp.base.core.common.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OutboxRetrySchedulerTest {
    private val fakeNowMs = 1_000_000L

    @Test
    fun firstRetryIsThirtySeconds() {
        val result = OutboxRetryScheduler.nextRetryAt(retryCount = 0, nowMs = fakeNowMs)
        assertEquals(fakeNowMs + 30_000L, result)
    }

    @Test
    fun secondRetryIsTwoMinutes() {
        val result = OutboxRetryScheduler.nextRetryAt(retryCount = 1, nowMs = fakeNowMs)
        assertEquals(fakeNowMs + 120_000L, result)
    }

    @Test
    fun thirdRetryIsFiveMinutes() {
        val result = OutboxRetryScheduler.nextRetryAt(retryCount = 2, nowMs = fakeNowMs)
        assertEquals(fakeNowMs + 300_000L, result)
    }

    @Test
    fun fourthRetryIsFifteenMinutes() {
        val result = OutboxRetryScheduler.nextRetryAt(retryCount = 3, nowMs = fakeNowMs)
        assertEquals(fakeNowMs + 900_000L, result)
    }

    @Test
    fun fifthAndBeyondRetryIsCappedAtOneHour() {
        val fifth = OutboxRetryScheduler.nextRetryAt(retryCount = 4, nowMs = fakeNowMs)
        val sixth = OutboxRetryScheduler.nextRetryAt(retryCount = 5, nowMs = fakeNowMs)
        val hundredth = OutboxRetryScheduler.nextRetryAt(retryCount = 100, nowMs = fakeNowMs)

        assertEquals(fakeNowMs + 3_600_000L, fifth)
        assertEquals(fakeNowMs + 3_600_000L, sixth)
        assertEquals(fakeNowMs + 3_600_000L, hundredth)
    }

    @Test
    fun retryIsAlwaysInTheFuture() {
        repeat(10) { retryCount ->
            val result = OutboxRetryScheduler.nextRetryAt(retryCount, nowMs = fakeNowMs)
            assertTrue(result > fakeNowMs, "Retry $retryCount should be in the future")
        }
    }

    @Test
    fun backoffIsMonotonicallyIncreasing() {
        val delays = (0..3).map {
            OutboxRetryScheduler.nextRetryAt(it, nowMs = fakeNowMs) - fakeNowMs
        }
        for (i in 1 until delays.size) {
            assertTrue(delays[i] > delays[i - 1], "Delay[$i]=${delays[i]} must be > delay[${i - 1}]=${delays[i - 1]}")
        }
    }
}
