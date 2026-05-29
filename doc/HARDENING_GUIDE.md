# Enterprise App Hardening & Reliability Guide

## 1. Chaos Engineering & Resilience Testing
To ensure the `Outbox Pattern` and `AppSyncWorker` survive real-world hostile environments, your QA team must execute the following Chaos Engineering matrix:

### 1.1. Network Throttling (Charles Proxy / Proxyman)
*   **Action:** Throttle the network to 3G/Edge (100kbps) with 5-10% packet drop.
*   **Expected Result:** The `AppSyncWorker` should not crash. Network calls should trigger the `Circuit Breaker`, log the attempt, and requeue the Outbox task with exponential backoff.

### 1.2. Process Death & Low Memory Killer (LMK)
*   **Action:** Send the app to the background and trigger a system kill (e.g., `adb shell am kill com.kmp.base`).
*   **Expected Result:** Upon reopening, the `Room KMP` database should have preserved all pending actions. `kmpworkmanager` must automatically resume the queue upon the next heartbeat.

### 1.3. Concurrency Chaos
*   **Action:** Rapidly tap multiple buttons that trigger network requests (e.g., "Like", "Save", "Transfer") simultaneously.
*   **Expected Result:** `BaseMviViewModel` atomicity ensures states do not corrupt. The Idempotency key interceptor in Ktor ensures no duplicate API executions on the server side.

### 1.4. The 401 Avalanche Stress Test
*   **Action:** Simulate session expiration while multiple background sync tasks are running.
*   **Expected Result:** The `401 Avalanche Mutex` in `NetworkClient.kt` must intercept the failure. Only one logout event should be emitted to the `GlobalEventBus`. The UI should show exactly one login prompt without flickering.

## 2. Crashlytics & APM (Datadog/Sentry) Integration
The current `AppTracer.kt`, `GlobalMviObserver`, and `PerformanceMonitor.kt` are ready to be hooked into actual APM providers.

### 2.1. Global Observability (MviObserver)
Use `GlobalMviObserver` to send custom breadcrumbs to Crashlytics before a crash happens. This provides 100% visibility into what the user was doing.
```kotlin
// Example extension to MviObserver
override fun onStateChanged(viewModelName: String, prev: Any, next: Any) {
    FirebaseCrashlytics.getInstance().log("[$viewModelName] State Change: ${next::class.simpleName}")
}
```

### 2.2. Tracking UI Jank & API Latency (Datadog/Sentry)
In `core:network`'s Ktor configuration, attach a performance interceptor:
```kotlin
install(HttpTimeout) { ... }
HttpResponseValidator {
    handleResponseExceptionWithRequest { exception, request ->
        // Sentry/Datadog capture exception
        APMService.recordNetworkFailure(request.url.toString(), exception)
    }
}
```
In `core:ui`, hook `FrameProfiler.kt` to send Drop Frame warnings to the APM if the frame rate consistently drops below 40 FPS.

## 3. iOS Silent Push Notification (APNs) Sync
With `kmpworkmanager` 2.4.3, iOS Background execution is heavily enhanced by APNs.

*   **Setup:** Ensure you have configured the Apple Push Notification service (APNs) certificates in your Apple Developer console.
*   **Workflow:**
    1.  Backend receives an update (e.g., new chat message, transaction status).
    2.  Backend sends a "Silent Push Notification" (payload `content-available: 1`).
    3.  iOS wakes up the app in the background for 30 seconds.
    4.  `AppSyncWorker` intercepts this trigger and aggressively clears the `OutboxDataSource` queue.
