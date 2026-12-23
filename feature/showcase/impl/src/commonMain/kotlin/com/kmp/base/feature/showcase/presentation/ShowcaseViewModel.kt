package com.kmp.base.feature.showcase.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.core.network.showcase.ChaosState
import com.kmp.base.core.network.showcase.NetworkEvent
import com.kmp.base.core.network.showcase.ShowcaseTools
import com.kmp.base.feature.showcase.data.ProbeResult
import com.kmp.base.feature.showcase.data.ShowcaseProbe

@Immutable
data class ShowcaseState(
    /** False in DEV, where only the inspector exists (no in-process server to inject faults). */
    val chaosAvailable: Boolean = false,
    val chaos: ChaosState = ChaosState(),
    val events: List<NetworkEvent> = emptyList(),
    val breaker: CircuitBreaker.State = CircuitBreaker.State.CLOSED,
    val probing: Boolean = false,
    val lastProbe: ProbeResult? = null,
)

/** The panel has nothing to report back to the screen: every outcome lives in the state. */
sealed interface ShowcaseSideEffect

class ShowcaseViewModel(
    private val tools: ShowcaseTools,
    private val probe: ShowcaseProbe,
) : BaseMviViewModel<ShowcaseState, ShowcaseSideEffect>(
        initialState = ShowcaseState(chaosAvailable = tools.chaos != null),
    ) {
    init {
        tools.chaos?.let { chaos ->
            launchEffect { chaos.state.collect { faults -> execute { reduce { copy(chaos = faults) } } } }
        }
        tools.inspector?.let { inspector ->
            launchEffect { inspector.events.collect { events -> execute { reduce { copy(events = events) } } } }
        }
    }

    fun setOffline(offline: Boolean) = tools.chaos?.setOffline(offline)

    fun setServerErrors(enabled: Boolean) = tools.chaos?.setServerErrors(enabled)

    fun setExtraLatency(millis: Long) = tools.chaos?.setExtraLatency(millis)

    fun expireNextToken() = tools.chaos?.expireNextToken()

    fun clearLog() = tools.inspector?.clear()

    fun runProbe() =
        execute {
            if (state.probing) return@execute
            reduce { copy(probing = true) }
            launchEffect(onFailure = { reduce { copy(probing = false) } }) {
                val result = probe.ping()
                val breaker = probe.breakerState()
                execute { reduce { copy(probing = false, lastProbe = result, breaker = breaker) } }
            }
        }

    fun resetAll() =
        execute {
            tools.chaos?.reset()
            launchEffect {
                probe.resetBreaker()
                execute { reduce { copy(breaker = CircuitBreaker.State.CLOSED, lastProbe = null) } }
            }
        }
}
