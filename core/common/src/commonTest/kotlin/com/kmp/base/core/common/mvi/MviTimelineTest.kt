package com.kmp.base.core.common.mvi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private data class SecretState(
    val otp: String = ""
)

private sealed interface SecretEffect {
    data class Welcome(
        val name: String
    ) : SecretEffect
}

private class OtpViewModel(
    dispatcher: kotlinx.coroutines.CoroutineDispatcher
) : BaseMviViewModel<SecretState, SecretEffect>(
        initialState = SecretState(),
        backgroundDispatcher = dispatcher
    ) {
    fun type(code: String) = execute { reduce { copy(otp = code) } }

    fun welcome() = execute { postSideEffect(SecretEffect.Welcome("Alice")) }

    fun fail() = execute { error("boom 123456") }

    fun dispose() = onCleared()
}

@OptIn(ExperimentalCoroutinesApi::class)
class MviTimelineTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        GlobalMviObserver.timeline = null
        Dispatchers.resetMain()
    }

    @Test
    fun recordsTheLifecycleOfARealViewModelByTypeNameOnly() =
        runTest(dispatcher) {
            val timeline = MviTimeline().also { GlobalMviObserver.timeline = it }
            val viewModel = OtpViewModel(dispatcher)

            viewModel.type("123456")
            viewModel.welcome()
            viewModel.fail()
            viewModel.dispose()

            val rows = timeline.events.value
                .reversed()
                .map { Triple(it.viewModel, it.kind, it.detail) }
            assertEquals(
                listOf(
                    Triple("OtpViewModel", MviEventKind.CREATED, ""),
                    Triple("OtpViewModel", MviEventKind.STATE, "SecretState"),
                    Triple("OtpViewModel", MviEventKind.EFFECT, "Welcome"),
                    Triple("OtpViewModel", MviEventKind.ERROR, "IllegalStateException"),
                    Triple("OtpViewModel", MviEventKind.CLEARED, "")
                ),
                rows
            )
            // Nothing typed, shown or thrown leaks into the timeline: only type names.
            val text = timeline.events.value.toString()
            assertFalse("123456" in text)
            assertFalse("Alice" in text)
        }

    @Test
    fun consecutiveStateChangesOfOneViewModelShareARow() =
        runTest(dispatcher) {
            val timeline = MviTimeline().also { GlobalMviObserver.timeline = it }
            val viewModel = OtpViewModel(dispatcher)

            repeat(40) { viewModel.type("$it") }
            viewModel.welcome()
            viewModel.type("x")

            val newest = timeline.events.value
            val kinds = newest.map { it.kind }
            val expected = listOf(MviEventKind.STATE, MviEventKind.EFFECT, MviEventKind.STATE)
                .plus(MviEventKind.CREATED)
            assertEquals(expected, kinds)
            assertEquals(listOf(1, 1, 40, 1), newest.map { it.count })
        }

    @Test
    fun keepsOnlyTheNewestRows() {
        val timeline = MviTimeline(capacity = 3)
        repeat(5) { timeline.record("Vm$it", MviEventKind.CREATED, "") }

        assertEquals(listOf("Vm4", "Vm3", "Vm2"), timeline.events.value.map { it.viewModel })
        assertEquals(listOf(5L, 4L, 3L), timeline.events.value.map { it.sequence })
    }

    @Test
    fun recordsNothingUntilATimelineIsInstalled() =
        runTest(dispatcher) {
            val viewModel = OtpViewModel(dispatcher)
            viewModel.type("1")

            val timeline = MviTimeline().also { GlobalMviObserver.timeline = it }
            assertTrue(timeline.events.value.isEmpty())
            viewModel.type("2")
            assertEquals(1, timeline.events.value.size)
        }
}
