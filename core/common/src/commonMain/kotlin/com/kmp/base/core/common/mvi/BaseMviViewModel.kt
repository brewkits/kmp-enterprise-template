package com.kmp.base.core.common.mvi

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import com.kmp.base.core.common.util.Relay
import com.kmp.base.core.common.util.native.NativeCancellable
import androidx.lifecycle.SavedStateHandle
import com.kmp.base.core.common.exception.AppCoroutineExceptionHandler
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.common.metrics.StateSizeReporter
import com.kmp.base.core.telemetry.AppTracer
import com.kmp.base.core.common.analytics.AnalyticsEvent
import com.kmp.base.core.common.analytics.AnalyticsTracker
import kotlinx.serialization.json.Json
import kotlinx.serialization.KSerializer
import kotlin.time.Clock
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile

/*
 * Enhanced MVI implementation with Performance Monitoring and Fault Isolation.
 */

/**
 * Implemented by [BaseMviViewModel] to let platform bridges (e.g. iOS [NativeViewModelBridge])
 * trigger cleanup without accessing the protected [ViewModel.onCleared].
 */
interface Clearable {
    fun clear()
}

/**
 * Implemented by [BaseMviViewModel] to let platform bridges (e.g. iOS [NativeCancellable])
 * register handles that must be cleaned up on deinit.
 */
interface SubscriptionTracker : Clearable {
    fun trackSubscription(cancellable: NativeCancellable)
}

abstract class BaseMviViewModel<STATE : Any, SIDE_EFFECT : Any>(
    protected val initialState: STATE,
    private val savedStateHandle: SavedStateHandle? = null,
    private val stateSerializer: KSerializer<STATE>? = null,
    /**
     * Dispatcher used by [launchEffect] and by the debounced state-persistence job.
     *
     * Defaults to [kotlinx.coroutines.Dispatchers.Default]. The KDoc here used to claim
     * `Dispatchers.IO`, and [saveState] claimed it kept CPU work off "backgroundDispatcher
     * (Dispatchers.IO)" while launching on that very dispatcher — three statements describing
     * a separation that did not exist. It is one dispatcher, and it is `Default`.
     *
     * Override in tests with `UnconfinedTestDispatcher` or `StandardTestDispatcher` to keep
     * all coroutines on the test thread.
     */
    private val backgroundDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default,
) : ViewModel(),
    MviContainer<STATE, SIDE_EFFECT>,
    SubscriptionTracker {
    /**
     * Public bridge to [onCleared] for use by platform adapters (e.g. iOS [NativeViewModelBridge]).
     * Kotlin ViewModel's [onCleared] is `protected`, so this provides a safe, public entry point.
     */
    final override fun clear() = onCleared()

    companion object {
        private const val KEY_STATE = "mvi_state_persistence"
        private const val SAVE_STATE_DEBOUNCE_MS = 300L

        /**
         * Hard limit for serialized State size.
         *
         * ⚠️ TRADE-OFF — saveState() runs synchronously on the Main Thread because
         * Android's onSaveInstanceState() framework callback is synchronous by design.
         * There is no way around this without abandoning SavedStateHandle entirely.
         *
         * MITIGATION RULES (enforce in code review):
         *  1. STATE must never contain raw list data (chatMessages, searchResults, etc.).
         *     Use IDs or pagination cursors — not full objects.
         *  2. If encoded JSON exceeds [MAX_SERIALIZATION_SIZE], saveState() silently skips
         *     persistence. The 50KB cap prevents TransactionTooLargeException.
         *  3. States approaching the cap will cause measurable Jank (~2-5ms per 10KB on
         *     mid-range devices). Keep your State objects lean.
         */
        private const val MAX_SERIALIZATION_SIZE = 50_000

        /**
         * Emit a Logcat warning when State JSON exceeds this size, well before the hard cap.
         * Gives developers an early signal to slim down their State.
         */
        private const val WARN_SERIALIZATION_SIZE = 10_000

        private const val SLOW_INTENT_THRESHOLD_MS = 50L // Warn at 50ms — anything longer risks visible lag

        /**
         * How long an intent may hold the queue before the watchdog logs an error.
         * Named rather than inlined so the value and the message can never disagree — the
         * KDoc on [isWatchdogCancelEnabled] used to say 100ms while the code slept 500ms.
         */
        private const val WATCHDOG_TIMEOUT_MS = 500L
    }

    /**
     * Override in subclasses to receive [AnalyticsEvent.SlowIntentDetected] events when
     * an intent exceeds [SLOW_INTENT_THRESHOLD_MS]. Defaults to null (no tracking).
     *
     * Example (in a concrete ViewModel with Koin injection):
     * ```kotlin
     * override val analyticsTracker = get<AnalyticsTracker>()
     * ```
     */
    protected open val analyticsTracker: AnalyticsTracker? = null

    /**
     * Whether the MVI watchdog runs at all.
     *
     * When `true` (the default) a companion coroutine is launched for every intent and logs an
     * error if the intent holds the queue longer than `WATCHDOG_TIMEOUT_MS`
     * (500ms). It never cancels the intent — a thermally-throttled device can legitimately
     * exceed the threshold, and cancelling mid-reduce would leave state half-updated.
     *
     * Turn it off in release builds to avoid an extra coroutine per intent:
     * ```kotlin
     * override val isWatchdogCancelEnabled = BuildConfig.DEBUG
     * ```
     *
     * (The name is kept for source compatibility; it gates reporting, not cancellation.)
     */
    protected open val isWatchdogCancelEnabled: Boolean = true

    /**
     * Pre-encoded JSON cache populated by the debounced [saveState] path on Dispatchers.Default.
     * [saveStateSync] writes this cache to [savedStateHandle] on Main Thread, avoiding a
     * synchronous JSON encoding call on the Main Thread which would cause Jank on large States.
     *
     * Marked @Volatile so the write from Default thread is immediately visible on Main thread.
     */
    @Volatile private var cachedStateJson: String? = null

    // Declared before the init blocks: they start a coroutine that may use these immediately.
    private val saveStateLock = kotlinx.atomicfu.locks.SynchronizedObject()
    private var saveStateJob: kotlinx.coroutines.Job? = null

    private val _state = MutableStateFlow(restoreState() ?: initialState)
    override val state: StateFlow<STATE> = _state.asStateFlow()

    init {
        GlobalMviObserver.onViewModelCreated(this::class.simpleName ?: "UnknownViewModel")
        // 🛡️ Automatic State Persistence:
        // Triggered on every state change. [saveState] handles debouncing and background serialization.
        // Only for a ViewModel that persists state: for every other one this launched (and
        // cancelled) a debounce job on each state change — every 300ms price tick included —
        // just for saveState() to return at its first line.
        if (savedStateHandle != null) {
            viewModelScope.launch(backgroundDispatcher) {
                _state.collect { saveState() }
            }
        }
    }

    /**
     * Returns a [Flow] that emits only when [selector] produces a value different from
     * the previous emission. Compose UIs should call this instead of collecting [state]
     * directly when only a sub-property is needed, so recomposition is skipped for
     * changes that don't affect that property.
     *
     * Example:
     * ```kotlin
     * val isLoading by viewModel.distinctState { isLoading }.collectAsState(false)
     * ```
     */
    fun <T> distinctState(selector: STATE.() -> T): Flow<T> = _state.map { selector(it) }.distinctUntilChanged()

    // A Channel, not a SharedFlow with replay = 0: a SharedFlow drops every emission made while
    // nobody collects, so a LoginSuccess or ShowError raised during a configuration change or
    // while the screen was stopped (collectAsEffect pauses below STARTED) was silently lost.
    // A Channel keeps them until the screen collects again. Side effects are one-shot and each
    // screen has exactly one collector, which is the case a Channel is made for.
    private val _sideEffect = Channel<SIDE_EFFECT>(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val sideEffect: Flow<SIDE_EFFECT> = _sideEffect.receiveAsFlow()

    private val _uiRelay = Relay<UiAction>()
    val uiRelay: Flow<UiAction> = _uiRelay.events

    // UNLIMITED so that [execute] can enqueue with a non-suspending trySend that never fails
    // for capacity reasons. With the previous BUFFERED (64) channel, execute() had to wrap the
    // send in a coroutine to be able to suspend — and that indirection is what allowed intents
    // to reach the queue out of call order. Unbounded growth is not a practical risk here:
    // intents are user actions, and a queue that stops draining is already reported by the
    // watchdog as a blocking call inside execute { }.
    private val _intentChannel = Channel<suspend ExtendedMviScope<STATE, SIDE_EFFECT>.() -> Unit>(Channel.UNLIMITED)

    init {
        /*
         * ⚠️ TRADE-OFF — Sequential Intent Processing
         *
         * Intents are processed ONE AT A TIME (for loop over Channel). This is a deliberate
         * architectural choice for correctness: it prevents race conditions on `_state`.
         *
         * THE COST: If an intent contains a slow suspend call (e.g. a network call without
         * launchEffect), it blocks the entire queue. Subsequent user interactions — even
         * simple UI updates — will stall until the slow intent completes.
         *
         * THE RULE (non-negotiable — enforce in code review):
         *   ☑ reduce { ... }           → OK inside execute { }  (fast, atomic)
         *   ☑ postSideEffect(...)       → OK inside execute { }  (instant)
         *   ❌ repository.fetch()       → MUST be inside launchEffect { } — never directly in execute { }
         *   ❌ delay() / withTimeout()  → MUST be inside launchEffect { }
         *
         * The [SLOW_INTENT_THRESHOLD_MS] Logcat warning below is your automated enforcer.
         */
        viewModelScope.launch(AppCoroutineExceptionHandler.handler) {
            for (intent in _intentChannel) {
                val vmName = this@BaseMviViewModel::class.simpleName ?: "ViewModel"
                val trace = AppTracer.start("$vmName.intent")
                val startTime = Clock.System.now().toEpochMilliseconds()

                // 🛡️ MVI WATCHDOG: guards against blocking calls inside execute { }.
                //
                // Gated on [isWatchdogCancelEnabled], which until now was declared with fifteen
                // lines of KDoc describing a production safety switch and then never read — the
                // watchdog coroutine and its stacktrace capture ran unconditionally, once per
                // intent, including for intents that only flip a boolean.
                //
                // Note the watchdog only ever *reports*: it does not cancel the intent. On a
                // thermally-throttled device a legitimate CPU-bound intent can exceed the
                // threshold, and cancelling it would leave state half-updated.
                val watchdogJob = if (isWatchdogCancelEnabled) {
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(WATCHDOG_TIMEOUT_MS)
                        AppLogger.e(
                            "MVI_WATCHDOG",
                            "⛔ MVI WATCHDOG: Intent in $vmName blocked the queue for " +
                                ">${WATCHDOG_TIMEOUT_MS}ms. MUST move blocking calls " +
                                "(network, db, flow.collect) to launchEffect { }."
                            // No stacktrace: it was captured in this watchdog coroutine, so it
                            // showed delay() and the launcher, never the intent that blocked.
                        )
                        trace.setAttribute("watchdog_timeout", "true")
                    }
                } else {
                    null
                }

                try {
                    intent(createScope())
                } finally {
                    watchdogJob?.cancel()
                }

                // Never let a diagnostic-only failure (e.g. a throwing analyticsTracker override)
                // escape this loop — that would permanently stop this ViewModel from consuming
                // any further intents, since this coroutine is the sole channel consumer.
                try {
                    val duration = Clock.System.now().toEpochMilliseconds() - startTime
                    if (duration > SLOW_INTENT_THRESHOLD_MS) {
                        AppLogger.w(
                            "MVI_PERF",
                            "⚠️ SLOW INTENT DETECTED in ${this@BaseMviViewModel::class.simpleName}: " +
                                "intent took ${duration}ms (warn at ${SLOW_INTENT_THRESHOLD_MS}ms). " +
                                "Keep execute { } under 16ms to maintain 60fps."
                        )
                        trace.setAttribute("slow", "true")
                        analyticsTracker?.track(AnalyticsEvent.SlowIntentDetected(vmName, duration))
                    }
                    trace.end()
                } catch (e: Exception) {
                    AppLogger.e("MVI_PERF", "Slow-intent diagnostics failed: ${e.message}", e)
                }
            }
        }
    }

    private fun createScope() =
        object : ExtendedMviScope<STATE, SIDE_EFFECT> {
            override val state: STATE get() = _state.value

            override suspend fun reduce(reducer: STATE.() -> STATE) {
                val previousState = _state.value
                _state.update { reducer(it) }
                val nextState = _state.value
                if (previousState !== nextState) {
                    GlobalMviObserver.onStateChanged(
                        viewModelName = this@BaseMviViewModel::class.simpleName ?: "UnknownViewModel",
                        previousState = previousState,
                        nextState = nextState
                    )
                }
            }

            override suspend fun postSideEffect(effect: SIDE_EFFECT) {
                GlobalMviObserver.onSideEffectDispatched(
                    viewModelName = this@BaseMviViewModel::class.simpleName ?: "UnknownViewModel",
                    effect = effect
                )
                // Never suspends (DROP_OLDEST); after onCleared() the closed channel just ignores it.
                _sideEffect.trySend(effect)
            }

            override fun dispatch(action: UiAction) {
                _uiRelay.dispatch(action)
            }

            override fun launchEffect(block: suspend () -> Unit) {
                viewModelScope.launch(AppCoroutineExceptionHandler.handler + backgroundDispatcher) { block() }
            }

            override fun launchEffect(
                onFailure: suspend ExtendedMviScope<STATE, SIDE_EFFECT>.(Exception) -> Unit,
                block: suspend () -> Unit
            ) {
                this@BaseMviViewModel.launchEffect(onFailure, block)
            }
        }

    /**
     * Directly applies [reducer] to the current state without going through the intent queue.
     *
     * Use ONLY inside [launchEffect] flow collectors where:
     *  - You're already off the Main thread (safe to call from any thread — MutableStateFlow.update is atomic)
     *  - You do NOT need ordering guarantees relative to other intents
     *  - Wrapping in [execute] would cause needless queue overhead per emission
     *
     * Do NOT call from UI event handlers — those must go through [execute] for sequential ordering.
     */
    @UnsafeMviApi
    protected fun reduceState(reducer: STATE.() -> STATE) {
        val previousState = _state.value
        _state.update { reducer(it) }
        val nextState = _state.value
        if (previousState !== nextState) {
            GlobalMviObserver.onStateChanged(
                viewModelName = this@BaseMviViewModel::class.simpleName ?: "UnknownViewModel",
                previousState = previousState,
                nextState = nextState
            )
        }
    }

    fun onAction(action: UiAction) = execute { dispatch(action) }

    /**
     * Launches a long-running effect (network, DB) that runs on [backgroundDispatcher].
     * Use this instead of wrapping [ExtendedMviScope.launchEffect] inside [execute]
     * to avoid unnecessary intent-queue overhead for async-only work.
     */
    protected fun launchEffect(block: suspend () -> Unit) {
        viewModelScope.launch(AppCoroutineExceptionHandler.handler + backgroundDispatcher) { block() }
    }

    /**
     * Like [launchEffect], but an exception thrown by [block] is handed to [onFailure], run as
     * an intent (so it can `reduce` and `postSideEffect`), instead of escaping to the global
     * handler. Use it whenever the effect was started after setting a loading flag: without
     * it, an unexpected exception (storage, parsing) left that flag set and the screen
     * spinning for good.
     */
    protected fun launchEffect(
        onFailure: suspend ExtendedMviScope<STATE, SIDE_EFFECT>.(Exception) -> Unit,
        block: suspend () -> Unit
    ) {
        viewModelScope.launch(AppCoroutineExceptionHandler.handler + backgroundDispatcher) {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception
            ) {
                AppLogger.e("MVI_EFFECT", "Effect in ${this@BaseMviViewModel::class.simpleName} failed", e)
                execute { onFailure(e) }
            }
        }
    }

    override fun execute(
        timeoutMs: Long?,
        onCancel: (suspend (Exception) -> Unit)?,
        block: suspend ExtendedMviScope<STATE, SIDE_EFFECT>.() -> Unit
    ) {
        // Enqueued with trySend rather than `viewModelScope.launch { channel.send(...) }`.
        //
        // Sequential processing is this class's central guarantee, but wrapping the send in a
        // coroutine undermined it: each execute() call scheduled an independent coroutine, and
        // the order in which those coroutines reached `send` is not the order execute() was
        // called in — off the main thread, or once the 64-slot buffer filled and `send`
        // suspended, two intents could swap places. trySend enqueues synchronously on the
        // caller's thread, so queue order is call order.
        val intent: suspend ExtendedMviScope<STATE, SIDE_EFFECT>.() -> Unit = intent@{
            val vmName = this@BaseMviViewModel::class.simpleName ?: "UnknownViewModel"
            try {
                GlobalMviObserver.onIntentExecuted(vmName, "Lambda Intent")
                if (timeoutMs != null) {
                    kotlinx.coroutines.withTimeout(timeoutMs) {
                        block()
                    }
                } else {
                    block()
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) {
                    AppLogger.w("MVI_INTENT", "Intent cancelled: ${e.message}")
                    onCancel?.invoke(e)
                    // Re-throw only when the intent loop itself is being cancelled. A timeout, or a
                    // cancellation raised inside the block, must not stop the only consumer of
                    // the intent queue.
                    currentCoroutineContext().ensureActive()
                    return@intent
                }
                GlobalMviObserver.onError(vmName, e)
                AppLogger.e("MVI_INTENT", "Intent failed: ${e.message}", e)
                onCancel?.invoke(e)
            }
        }

        val result = _intentChannel.trySend(intent)
        // The channel is UNLIMITED, so the only way this fails is a closed channel — i.e. the
        // ViewModel was already cleared. That is benign (the work has nowhere to go) but worth
        // a debug line, because an intent dispatched after onCleared usually means a UI
        // callback outlived its owner.
        if (result.isFailure && result.isClosed) {
            AppLogger.w(
                "MVI_INTENT",
                "Intent dispatched to ${this::class.simpleName} after onCleared() — ignored."
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        GlobalMviObserver.onViewModelCleared(this::class.simpleName ?: "UnknownViewModel")
        _intentChannel.close()
        _sideEffect.close()
        saveStateJob?.cancel()
        // Cancel all tracked subscriptions from iOS (NativeCancellable handles)
        // Note: no lock needed here — onCleared() and trackSubscription() both run on the
        // ViewModel's coroutine scope, which is already cancelled at this point.
        _trackedCancellables.forEach { it.cancel() }
        _trackedCancellables.clear()

        // 🛡️ MEMORY LEAK CANARY:
        // Register this ViewModel for leak tracking. If it's not collected after 7s,
        // it means something (likely a long-running coroutine or a static ref) is leaking it.
        com.kmp.base.core.telemetry.LeakCanaryBridge.watch(
            instance = this,
            name = this::class.simpleName ?: "UnknownViewModel"
        )
    }

    // Deliberately NOT open. [restoreSavableState] is called from the `_state` property
    // initializer, and an overridable method invoked during construction would run before the
    // subclass's own fields are initialised — a classic source of null-on-a-non-null-field
    // crashes. Subclasses that need to slim down persisted state implement
    // [PartialSavableState] instead, which is the supported extension point and is applied
    // below. Nothing in the codebase overrode these.
    protected fun extractSavableState(state: STATE): String? {
        val serializer = stateSerializer ?: return null

        // 🛡️ Resolve "Silent State Drop": If state provides a slimmed-down version, use it.
        // This prevents transaction overflows (50KB cap) when the main state has large lists.
        val savableState = if (state is PartialSavableState<*>) {
            @Suppress("UNCHECKED_CAST")
            (state as PartialSavableState<STATE>).toSavableState()
        } else {
            state
        }

        return try {
            val json = Json.encodeToString(serializer, savableState)
            when {
                json.length > MAX_SERIALIZATION_SIZE -> {
                    AppLogger.e(
                        "MVI_STATE",
                        "⛔ saveState() SKIPPED for ${this::class.simpleName}: " +
                            "State JSON is ${json.length} chars, exceeds hard limit of $MAX_SERIALIZATION_SIZE. " +
                            "Remove list data from State — store IDs or cursors only."
                    )
                    StateSizeReporter.reportStateSize(
                        screenName = this::class.simpleName ?: "Unknown",
                        sizeBytes = json.length,
                        isWarning = false,
                        isHardLimit = true
                    )
                    null
                }

                json.length > WARN_SERIALIZATION_SIZE -> {
                    AppLogger.w(
                        "MVI_STATE",
                        "⚠️ saveState() WARNING for ${this::class.simpleName}: " +
                            "State JSON is ${json.length} chars (warn threshold: $WARN_SERIALIZATION_SIZE). " +
                            "Consider slimming State to avoid Jank on background transition."
                    )
                    StateSizeReporter.reportStateSize(
                        screenName = this::class.simpleName ?: "Unknown",
                        sizeBytes = json.length,
                        isWarning = true,
                        isHardLimit = false
                    )
                    json
                }

                else -> {
                    json
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    /** See [extractSavableState] for why this is `final`. */
    protected fun restoreSavableState(json: String): STATE? {
        val serializer = stateSerializer ?: return null
        return try {
            Json.decodeFromString(serializer, json)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Tracks [NativeCancellable] handles returned by [NativeFlow.subscribe] on iOS.
     *
     * Swift callers that lose the reference to a NativeCancellable without calling cancel()
     * would keep the underlying CoroutineScope alive indefinitely. Registering the handle
     * here ensures all subscriptions are cancelled automatically when onCleared() runs.
     *
     * Usage in Swift:
     * ```swift
     * let cancellable = viewModel.state.asNativeStateFlow().subscribe(onEach: ..., onCompletion: ...)
     * viewModel.trackSubscription(cancellable)   // ← safe: auto-cancelled on deinit
     * ```
     *
     * Uses a lightweight SynchronizedObject to protect the list. This avoids the overhead of
     * launching a new coroutine just to add an item to a list, while preventing the O(n) list
     * copy that `atomicfu` causes.
     */
    private val cancellablesLock = kotlinx.atomicfu.locks.SynchronizedObject()
    private val _trackedCancellables = mutableListOf<NativeCancellable>()

    override fun trackSubscription(cancellable: NativeCancellable) {
        kotlinx.atomicfu.locks.synchronized(cancellablesLock) {
            _trackedCancellables.add(cancellable)
        }
    }

    internal fun saveState() {
        if (savedStateHandle == null) return

        kotlinx.atomicfu.locks.synchronized(saveStateLock) {
            saveStateJob?.cancel()
            // JSON serialization is CPU-bound, so this belongs on Dispatchers.Default — which
            // is exactly what backgroundDispatcher defaults to. (The previous comment claimed
            // backgroundDispatcher was Dispatchers.IO and "reserved" for launchEffect, while
            // launching on it here; there is only one dispatcher and it is Default.)
            saveStateJob = viewModelScope.launch(backgroundDispatcher) {
                kotlinx.coroutines.delay(SAVE_STATE_DEBOUNCE_MS)
                val json = extractSavableState(_state.value) ?: return@launch
                cachedStateJson = json // cache for saveStateSync
                // Try to set on Main thread to avoid concurrent modification issues with SavedStateHandle
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    savedStateHandle[KEY_STATE] = json
                }
            }
        }
    }

    /**
     * Force save state synchronously, called from onBackground or onSaveInstanceState.
     *
     * Uses a [cachedStateJson] pre-encoded by the debounced [saveState] path to avoid
     * running JSON encoding on the Main Thread. Falls back to synchronous encoding only
     * if the cache is empty (e.g. first save before debounce fires).
     *
     * The fallback is acceptable: if cachedStateJson is null, the State is likely small
     * (it hasn't changed since init), so Main Thread encoding cost is negligible.
     */
    internal fun saveStateSync() {
        if (savedStateHandle == null) return
        kotlinx.atomicfu.locks.synchronized(saveStateLock) {
            saveStateJob?.cancel()
        }

        // 🛡️ ZERO-JANK POLICY: We ONLY use the background-encoded cached state.
        // If the cache is null (e.g., user pressed Home immediately after launch before the
        // SAVE_STATE_DEBOUNCE_MS window elapsed), we DROP the save. In Fintech, we prioritize a completely
        // fluid OS transition (0ms Main Thread block) over perfectly fresh state restoration
        // during extreme edge cases.
        val json = cachedStateJson ?: return
        savedStateHandle[KEY_STATE] = json
    }

    private fun restoreState(): STATE? {
        val json: String = savedStateHandle?.get<String>(KEY_STATE) ?: return null
        return restoreSavableState(json)
    }
}

interface ExtendedMviScope<STATE : Any, SIDE_EFFECT : Any> : MviScope<STATE, SIDE_EFFECT> {
    val state: STATE

    fun dispatch(action: UiAction)

    fun launchEffect(block: suspend () -> Unit)

    /** [launchEffect] whose failure is handled by [onFailure], run as an intent. */
    fun launchEffect(
        onFailure: suspend ExtendedMviScope<STATE, SIDE_EFFECT>.(Exception) -> Unit,
        block: suspend () -> Unit
    )
}
