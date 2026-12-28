package com.kmp.base.feature.synergydemo.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.ui.sdui.SduiComponent
import com.kmp.base.feature.synergydemo.data.ParseResult
import com.kmp.base.feature.synergydemo.data.StormResult
import com.kmp.base.feature.synergydemo.data.StressLab

@Immutable
data class SynergyDemoState(
    val stormAvailable: Boolean = false,
    val storming: Boolean = false,
    val storm: StormResult? = null,
    val sduiLoading: Boolean = false,
    val sdui: SduiComponent? = null,
    val sduiFailed: Boolean = false,
    val parsing: Boolean = false,
    val parse: ParseResult? = null,
)

/** Every outcome lives in the state. */
sealed interface SynergyDemoSideEffect

/** The stress lab: each button runs a real test against the production stack. */
class SynergyDemoViewModel(
    private val lab: StressLab,
) : BaseMviViewModel<SynergyDemoState, SynergyDemoSideEffect>(
        initialState = SynergyDemoState(stormAvailable = lab.canStorm),
    ) {
    fun runRefreshStorm() =
        execute {
            if (state.storming || !state.stormAvailable) return@execute
            reduce { copy(storming = true, storm = null) }
            launchEffect(onFailure = { reduce { copy(storming = false) } }) {
                val result = lab.refreshStorm()
                execute { reduce { copy(storming = false, storm = result) } }
            }
        }

    fun loadServerDrivenUi() =
        execute {
            if (state.sduiLoading) return@execute
            reduce { copy(sduiLoading = true, sduiFailed = false) }
            launchEffect(onFailure = { reduce { copy(sduiLoading = false, sduiFailed = true) } }) {
                val tree = lab.serverDrivenHome()
                execute { reduce { copy(sduiLoading = false, sdui = tree, sduiFailed = tree == null) } }
            }
        }

    fun runParse() =
        execute {
            if (state.parsing) return@execute
            reduce { copy(parsing = true, parse = null) }
            launchEffect(onFailure = { reduce { copy(parsing = false) } }) {
                val result = lab.parseQuotes()
                execute { reduce { copy(parsing = false, parse = result) } }
            }
        }
}
