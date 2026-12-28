package com.kmp.base.core.telemetry

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// ── Helpers ───────────────────────────────────────────────────────────────────

class FakeLeakTracker : LeakTracker {
    val watchedNames = mutableListOf<String>()

    override fun watch(
        instance: Any,
        name: String
    ) {
        watchedNames.add(name)
    }
}

// ── LeakCanaryBridge ──────────────────────────────────────────────────────────

class LeakCanaryBridgeTest {
    @Test
    fun `watch delegates to registered tracker`() {
        val fake = FakeLeakTracker()
        LeakCanaryBridge.init(fake)

        LeakCanaryBridge.watch(Any(), "UserViewModel")

        assertEquals(listOf("UserViewModel"), fake.watchedNames)
    }

    @Test
    fun `init replaces previous tracker`() {
        val first = FakeLeakTracker()
        val second = FakeLeakTracker()

        LeakCanaryBridge.init(first)
        LeakCanaryBridge.init(second)
        LeakCanaryBridge.watch(Any(), "Screen")

        assertTrue(first.watchedNames.isEmpty())
        assertEquals(listOf("Screen"), second.watchedNames)
    }
}

// ── RealLeakTracker ───────────────────────────────────────────────────────────

@OptIn(ExperimentalCoroutinesApi::class)
class RealLeakTrackerTest {
    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private fun makeTracker(onLeak: (String) -> Unit = {}) =
        RealLeakTracker(
            appScope = testScope,
            gracePeriodMs = 5_000L,
            postGcCheckMs = 2_000L,
            reporter = onLeak,
        )

    @Test
    fun `does not fire reporter before grace period ends`() =
        testScope.runTest {
            var fired = false
            val tracker = makeTracker { fired = true }

            @Suppress("UNUSED_VARIABLE")
            val held = Any()
            tracker.watch(held, "ViewModel")

            advanceTimeBy(6_999L) // inside 5s + 2s = 7s window
            assertFalse(fired, "Reporter must not fire before 7s total")
        }

    @Test
    fun `fires reporter when object is still reachable after grace + gc window`() =
        testScope.runTest {
            val leaked = mutableListOf<String>()
            val tracker = makeTracker { name -> leaked.add(name) }

            @Suppress("UNUSED_VARIABLE")
            val held = Any() // strong ref → object NOT collected
            tracker.watch(held, "LeakedViewModel")

            advanceTimeBy(7_001L)
            assertEquals(listOf("LeakedViewModel"), leaked)
        }

    @Test
    fun `watch passes correct name to reporter`() =
        testScope.runTest {
            val reported = mutableListOf<String>()
            val tracker = makeTracker { name -> reported.add(name) }

            @Suppress("UNUSED_VARIABLE")
            val a = Any()
            tracker.watch(a, "Alpha")
            @Suppress("UNUSED_VARIABLE")
            val b = Any()
            tracker.watch(b, "Beta")

            advanceTimeBy(8_000L)
            assertTrue(reported.containsAll(listOf("Alpha", "Beta")))
        }
}
