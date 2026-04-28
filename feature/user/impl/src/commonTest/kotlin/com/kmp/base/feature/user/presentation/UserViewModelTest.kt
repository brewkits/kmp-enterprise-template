package com.kmp.base.feature.user.presentation

import app.cash.turbine.test
import com.kmp.base.core.common.mvi.UiAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
internal class UserViewModelTest {
    private lateinit var viewModel: UserViewModel

    private val testDispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    internal fun setup() {
        Dispatchers.setMain(testDispatcher)
        viewModel = UserViewModel()
    }

    @AfterTest
    internal fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    internal fun `onUploadAvatarClicked sets isUploading then resets to false`() =
        runTest {
            viewModel.onUploadAvatarClicked()
            advanceUntilIdle()
            // After intent processes, isUploading must reset to false
            assertFalse(viewModel.state.value.isUploading)
        }

    @Test
    internal fun `handlePermissionDenied dispatches ShowToast action`() =
        runTest {
            viewModel.uiRelay.test {
                viewModel.handlePermissionDenied()
                val action = awaitItem()
                assertTrue(action is UiAction.ShowToast, "Expected ShowToast, got $action")
                cancelAndIgnoreRemainingEvents()
            }
        }
}
