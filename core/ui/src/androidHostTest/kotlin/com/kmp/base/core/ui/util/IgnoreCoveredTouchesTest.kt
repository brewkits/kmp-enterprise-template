package com.kmp.base.core.ui.util

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** Sends the touch Android sends when another app's window lies over the button. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class IgnoreCoveredTouchesTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var root: View
    private var confirmed = 0

    @Composable
    private fun ConfirmButton(protected: Boolean) {
        if (protected) IgnoreCoveredTouches()
        root = LocalView.current
        Box(Modifier.size(100.dp).testTag("confirm").clickable { confirmed++ })
    }

    private fun tap(flags: Int) {
        val at = compose
            .onNodeWithTag("confirm")
            .fetchSemanticsNode()
            .boundsInWindow.center
        compose.runOnUiThread {
            val down = SystemClock.uptimeMillis()
            val finger = arrayOf(MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_FINGER })
            val point = arrayOf(
                MotionEvent.PointerCoords().apply {
                    x = at.x
                    y = at.y
                    pressure = 1f
                    size = 1f
                }
            )
            listOf(MotionEvent.ACTION_DOWN to 0L, MotionEvent.ACTION_UP to 50L).forEach { (action, after) ->
                val source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                root.rootView.dispatchTouchEvent(
                    MotionEvent.obtain(
                        down,
                        down + after,
                        action,
                        1,
                        finger,
                        point,
                        0,
                        0,
                        1f,
                        1f,
                        0,
                        0,
                        source,
                        flags,
                    )
                )
            }
        }
        compose.waitForIdle()
    }

    private fun assertOnlyUncoveredTouchesCount() {
        compose.waitForIdle()
        tap(flags = MotionEvent.FLAG_WINDOW_IS_OBSCURED)
        assertEquals(0, confirmed, "a covered touch went through")
        tap(flags = 0)
        assertEquals(1, confirmed, "an ordinary touch must still work")
    }

    @Test
    fun `a dialog ignores a touch through another window`() {
        compose.setContent { Dialog(onDismissRequest = {}) { ConfirmButton(protected = true) } }
        assertOnlyUncoveredTouchesCount()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `a bottom sheet ignores a touch through another window`() {
        compose.setContent {
            ModalBottomSheet(
                onDismissRequest = {},
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            ) { ConfirmButton(protected = true) }
        }
        assertOnlyUncoveredTouchesCount()
    }

    /** Proves the touch above is a real one: without the protection it confirms. */
    @Test
    fun `an unprotected dialog accepts it`() {
        compose.setContent { Dialog(onDismissRequest = {}) { ConfirmButton(protected = false) } }
        compose.waitForIdle()
        tap(flags = MotionEvent.FLAG_WINDOW_IS_OBSCURED)
        assertEquals(1, confirmed)
    }
}
