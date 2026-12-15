package com.kmp.base.core.common.mvi

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.BeforeTest
import kotlin.test.AfterTest
import app.cash.turbine.test

@Serializable
data class TestState(
    val count: Int = 0
)

sealed class TestSideEffect {
    object Success : TestSideEffect()
}

class TestViewModel(
    initialState: TestState = TestState(),
    savedStateHandle: SavedStateHandle? = null,
    backgroundDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default
) : BaseMviViewModel<TestState, TestSideEffect>(
        initialState = initialState,
        savedStateHandle = savedStateHandle,
        stateSerializer = TestState.serializer(),
        backgroundDispatcher = backgroundDispatcher
    ) {
    fun increment() {
        execute {
            reduce { copy(count = count + 1) }
        }
    }

    fun cancelledIntent() {
        execute {
            throw kotlin.coroutines.cancellation.CancellationException("cancelled inside the block")
        }
    }

    fun triggerEffect() {
        execute {
            postSideEffect(TestSideEffect.Success)
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BaseMviViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state is correct`() =
        runTest {
            val viewModel = TestViewModel(TestState(count = 5), backgroundDispatcher = testDispatcher)
            assertEquals(5, viewModel.state.value.count)
        }

    @Test
    fun `a cancellation raised inside an intent does not stop later intents`() =
        runTest {
            val viewModel = TestViewModel(backgroundDispatcher = testDispatcher)
            viewModel.cancelledIntent()
            viewModel.increment()
            assertEquals(1, viewModel.state.value.count)
        }

    @Test
    fun `increment updates state`() =
        runTest {
            val viewModel = TestViewModel(backgroundDispatcher = testDispatcher)
            viewModel.increment()
            assertEquals(1, viewModel.state.value.count)
        }

    @Test
    fun `postSideEffect emits effect`() =
        runTest {
            val viewModel = TestViewModel(backgroundDispatcher = testDispatcher)

            viewModel.sideEffect.test {
                viewModel.triggerEffect()
                assertEquals(TestSideEffect.Success, awaitItem())
            }
        }

    @Test
    fun `saveState and restoreState works via SavedStateHandle`() =
        runTest {
            val scheduler = testScheduler
            val testDispatcher = kotlinx.coroutines.test.StandardTestDispatcher(scheduler)
            val savedStateHandle = SavedStateHandle()
            val viewModel = TestViewModel(savedStateHandle = savedStateHandle, backgroundDispatcher = testDispatcher)

            viewModel.increment()

            // Advance virtual time to trigger the debounced save job
            scheduler.advanceTimeBy(400)
            scheduler.runCurrent()

            viewModel.saveStateSync()

            // Create new ViewModel with the same SavedStateHandle
            val restoredViewModel = TestViewModel(savedStateHandle = savedStateHandle, backgroundDispatcher = testDispatcher)
            assertEquals(1, restoredViewModel.state.value.count)
        }
}
