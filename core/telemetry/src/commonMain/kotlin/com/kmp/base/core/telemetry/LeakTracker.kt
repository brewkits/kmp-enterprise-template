package com.kmp.base.core.telemetry

import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

public interface LeakTracker {
    public fun watch(
        instance: Any,
        name: String
    )
}

/**
 * Release-build tracker. [RealLeakTracker] forces a full garbage collection a few seconds after
 * every cleared view model (System.gc() on Android, a stop-the-world GC.collect() on iOS); that
 * is a debugging aid and must never run for real users.
 */
public object NoOpLeakTracker : LeakTracker {
    override fun watch(
        instance: Any,
        name: String
    ): Unit = Unit
}

/** Platform-specific weak reference creation. */
public expect fun createWeakReference(instance: Any): Any

/** Returns true if the referent is still reachable (not GC'd). */
public expect fun isAlive(weakRef: Any): Boolean

/** Platform-specific GC trigger. A hint only — not a guarantee. */
public expect fun triggerGc()

private val defaultReporter: (String) -> Unit = { name ->
    AppLogger.e("LeakTracker", "🚩 POTENTIAL MEMORY LEAK DETECTED: $name is still in memory after being cleared!")
    val trace = AppTracer.start("memory_leak")
    trace.setAttribute("object_name", name)
    trace.end()
}

/**
 * Lightweight memory leak detector inspired by LeakCanary.
 *
 * Tracks objects that should be GC'd after disposal (e.g. ViewModels after onCleared).
 * If the object is still alive after [gracePeriodMs] + a GC hint + [postGcCheckMs],
 * it calls [reporter] with the object's name.
 *
 * [reporter] is injectable so tests can observe the leak signal without side effects.
 */
public class RealLeakTracker(
    private val appScope: CoroutineScope,
    internal val gracePeriodMs: Long = 5_000L,
    internal val postGcCheckMs: Long = 2_000L,
    private val reporter: (name: String) -> Unit = defaultReporter,
) : LeakTracker {
    public override fun watch(
        instance: Any,
        name: String
    ) {
        val weakRef = createWeakReference(instance)
        appScope.launch {
            delay(gracePeriodMs)
            triggerGc()
            delay(postGcCheckMs)

            if (isAlive(weakRef)) {
                reporter(name)
            } else {
                AppLogger.d("LeakTracker", "✅ $name was successfully collected.")
            }
        }
    }
}
