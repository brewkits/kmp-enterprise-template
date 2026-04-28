package com.kmp.base.core.ui.component

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.kmp.base.core.common.permission.AppPermission
import com.kmp.base.core.common.permission.PermissionManager
import com.kmp.base.core.common.permission.PermissionState
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], packageName = "com.kmp.base.core.ui")
internal class PermissionButtonTest {
    @get:Rule
    internal val composeRule = createComposeRule()

    // A simple mock of PermissionManager for testing
    class FakePermissionManager(private val result: PermissionState) : PermissionManager {
        var callCount = 0

        override suspend fun checkPermission(permission: AppPermission): PermissionState = result

        override suspend fun requestPermission(permission: AppPermission): PermissionState {
            callCount++
            return result
        }

        override fun isDeclared(permission: AppPermission): Boolean = true

        override fun openAppSettings() {}
    }

    @Test
    internal fun permissionButton_callsRequestOnClicked() =
        runTest {
            val fakePermissionManager = FakePermissionManager(PermissionState.GRANTED)
            var wasClicked = false

            composeRule.setContent {
                PermissionButton(
                    title = "Click Me",
                    permission = AppPermission.CAMERA,
                    permissionManager = fakePermissionManager,
                    onClicked = { wasClicked = true }
                )
            }

            composeRule.onNodeWithText("Click Me").performClick()

            // Advance clock to let coroutine run
            composeRule.waitForIdle()

            assert(fakePermissionManager.callCount == 1)
            assert(wasClicked)
        }

    @Test
    internal fun permissionButton_deniedDoesNotCallClicked() =
        runTest {
            val fakePermissionManager = FakePermissionManager(PermissionState.DENIED)
            var wasClicked = false
            var wasDeniedCalled = false

            composeRule.setContent {
                PermissionButton(
                    title = "Click Me",
                    permission = AppPermission.CAMERA,
                    permissionManager = fakePermissionManager,
                    onClicked = { wasClicked = true },
                    onPermissionDenied = { wasDeniedCalled = true }
                )
            }

            composeRule.onNodeWithText("Click Me").performClick()
            composeRule.waitForIdle()

            assert(fakePermissionManager.callCount == 1)
            assert(!wasClicked)
            assert(wasDeniedCalled)
        }
}
