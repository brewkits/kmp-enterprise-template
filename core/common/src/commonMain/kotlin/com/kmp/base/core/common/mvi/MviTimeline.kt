package com.kmp.base.core.common.mvi

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What a [MviEvent] reports. Intents are absent: they reach the observer without a name. */
enum class MviEventKind { CREATED, STATE, EFFECT, ERROR, CLEARED }

/**
 * One row of the [MviTimeline].
 *
 * [detail] is a class name and nothing more (the state, effect or exception type): states and
 * effects can carry typed passwords, OTP codes or account data, so their contents are never
 * kept. [count] is how many consecutive identical events this row stands for: a market feed
 * updates its state several times a second and would otherwise fill the timeline by itself.
 */
data class MviEvent(
    val sequence: Long,
    val viewModel: String,
    val kind: MviEventKind,
    val detail: String,
    val count: Int = 1
)

/**
 * The latest MVI lifecycle events of every [BaseMviViewModel], newest first, for the demo's
 * X-ray view. Fed by [GlobalMviObserver] once installed in [GlobalMviObserver.timeline]; until
 * then (always, in staging and production) nothing is recorded or allocated.
 *
 * Recorded from any thread (`reduceState` runs off the main thread): the list is immutable and
 * replaced atomically.
 */
class MviTimeline(
    private val capacity: Int = DEFAULT_CAPACITY
) {
    private val _events = MutableStateFlow<List<MviEvent>>(emptyList())
    val events: StateFlow<List<MviEvent>> = _events.asStateFlow()

    internal fun record(
        viewModel: String,
        kind: MviEventKind,
        detail: String
    ) {
        _events.update { events ->
            val latest = events.firstOrNull()
            if (latest?.repeats(viewModel, kind, detail) == true) {
                listOf(latest.copy(count = latest.count + 1)) + events.drop(1)
            } else {
                val sequence = (latest?.sequence ?: 0L) + 1
                (listOf(MviEvent(sequence, viewModel, kind, detail)) + events).take(capacity)
            }
        }
    }

    private fun MviEvent.repeats(
        viewModel: String,
        kind: MviEventKind,
        detail: String
    ) = this.viewModel == viewModel && this.kind == kind && this.detail == detail

    fun clear() {
        _events.value = emptyList()
    }

    private companion object {
        const val DEFAULT_CAPACITY = 80
    }
}
