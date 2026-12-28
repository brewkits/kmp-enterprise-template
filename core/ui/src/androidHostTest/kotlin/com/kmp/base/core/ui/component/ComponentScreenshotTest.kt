package com.kmp.base.core.ui.component

import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.material.icons.filled.Close
import com.github.takahirom.roborazzi.captureRoboImage
import com.kmp.base.core.ui.component.AppBadge
import com.kmp.base.core.ui.component.AppFilterChip
import com.kmp.base.core.ui.component.AppSearchBar
import com.kmp.base.core.ui.component.AppTabRow
import com.kmp.base.core.ui.component.EmptyState
import com.kmp.base.core.ui.component.ErrorState
import com.kmp.base.core.ui.component.LoadingOverlay
import com.kmp.base.core.ui.component.PrimaryButton
import com.kmp.base.core.ui.theme.AppTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SNAP_PATH = "src/test/snapshots/images"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComponentScreenshotTest {
    @get:Rule val rule = createComposeRule()

    // ── PrimaryButton ─────────────────────────────────────────────────────────

    @Test fun snapshot_primary_button_enabled() {
        rule.setContent { AppTheme { PrimaryButton(title = "Submit", onClicked = {}) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/PrimaryButton_enabled.png", roborazziOptions = SnapshotOptions)
    }

    @Test fun snapshot_primary_button_disabled() {
        rule.setContent { AppTheme { PrimaryButton(title = "Submit", onClicked = {}, enabled = false) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/PrimaryButton_disabled.png", roborazziOptions = SnapshotOptions)
    }

    @Test fun snapshot_primary_button_loading() {
        rule.setContent { AppTheme { PrimaryButton(title = "Submit", onClicked = {}, isLoading = true) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/PrimaryButton_loading.png", roborazziOptions = SnapshotOptions)
    }

    // ── AppChip ───────────────────────────────────────────────────────────────

    @Test fun snapshot_app_chip_unselected() {
        rule.setContent { AppTheme { AppFilterChip(label = "Chip", selected = false, onToggle = {}) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppChip_unselected.png", roborazziOptions = SnapshotOptions)
    }

    @Test fun snapshot_app_chip_selected() {
        rule.setContent { AppTheme { AppFilterChip(label = "Chip", selected = true, onToggle = {}) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppChip_selected.png", roborazziOptions = SnapshotOptions)
    }

    // ── AppBadge ──────────────────────────────────────────────────────────────

    private fun badge(count: Int) =
        rule.setContent {
            AppTheme {
                AppBadge(count = count) { Icon(Icons.Default.Close, contentDescription = null) }
            }
        }

    @Test fun snapshot_app_badge_with_count() {
        badge(count = 5)
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppBadge_count.png", roborazziOptions = SnapshotOptions)
    }

    @Test fun snapshot_app_badge_overflow() {
        badge(count = 999)
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppBadge_overflow.png", roborazziOptions = SnapshotOptions)
    }

    // ── EmptyState ────────────────────────────────────────────────────────────

    @Test fun snapshot_empty_state_default() {
        rule.setContent { AppTheme { EmptyState(title = "No data available") } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/EmptyState_default.png", roborazziOptions = SnapshotOptions)
    }

    @Test fun snapshot_empty_state_with_action() {
        rule.setContent {
            AppTheme {
                EmptyState(
                    title = "No items found",
                    actionLabel = "Refresh",
                    onAction = {},
                )
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/EmptyState_with_action.png", roborazziOptions = SnapshotOptions)
    }

    // ── ErrorState ────────────────────────────────────────────────────────────

    @Test fun snapshot_error_state_default() {
        rule.setContent { AppTheme { ErrorState(title = "Something went wrong") } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/ErrorState_default.png", roborazziOptions = SnapshotOptions)
    }

    @Test fun snapshot_error_state_with_retry() {
        rule.setContent {
            AppTheme {
                ErrorState(
                    title = "Network error",
                    onRetry = {},
                )
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/ErrorState_with_retry.png", roborazziOptions = SnapshotOptions)
    }

    // ── LoadingOverlay ────────────────────────────────────────────────────────

    @Test fun snapshot_loading_overlay_visible() {
        rule.setContent { AppTheme { LoadingOverlay(visible = true) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/LoadingOverlay_visible.png", roborazziOptions = SnapshotOptions)
    }

    // ── AppSearchBar ──────────────────────────────────────────────────────────

    @Test fun snapshot_search_bar_empty() {
        rule.setContent {
            AppTheme {
                AppSearchBar(query = "", onQueryChange = {}, placeholder = "Search...")
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppSearchBar_empty.png", roborazziOptions = SnapshotOptions)
    }

    @Test fun snapshot_search_bar_with_text() {
        rule.setContent {
            AppTheme {
                AppSearchBar(query = "bitcoin", onQueryChange = {}, placeholder = "Search...")
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppSearchBar_with_text.png", roborazziOptions = SnapshotOptions)
    }

    // ── AppTabRow ─────────────────────────────────────────────────────────────

    @Test fun snapshot_tab_row_first_selected() {
        rule.setContent {
            AppTheme {
                AppTabRow(
                    tabs = listOf("Market", "Portfolio", "Settings"),
                    selectedIndex = 0,
                    onTabSelected = {},
                )
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppTabRow_first_selected.png", roborazziOptions = SnapshotOptions)
    }

    @Test fun snapshot_tab_row_middle_selected() {
        rule.setContent {
            AppTheme {
                AppTabRow(
                    tabs = listOf("Market", "Portfolio", "Settings"),
                    selectedIndex = 1,
                    onTabSelected = {},
                )
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppTabRow_middle_selected.png", roborazziOptions = SnapshotOptions)
    }

    // ── AppBar ────────────────────────────────────────────────────────────────

    @Test fun snapshot_app_bar_default() {
        rule.setContent { AppTheme { AppBar(title = "Settings") } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppBar_default.png", roborazziOptions = SnapshotOptions)
    }

    @Test fun snapshot_app_bar_with_back() {
        rule.setContent { AppTheme { AppBar(title = "Detail", onBack = {}) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppBar_with_back.png", roborazziOptions = SnapshotOptions)
    }

    // ── AppBottomSheet ────────────────────────────────────────────────────────

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun snapshot_bottom_sheet_default() {
        rule.setContent {
            AppTheme {
                AppBottomSheet(onDismiss = {}) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White)
                    )
                }
            }
        }
        rule
            .onNode(
                androidx.compose.ui.test
                    .isDialog()
            ).captureRoboImage("$SNAP_PATH/AppBottomSheet_default.png", roborazziOptions = SnapshotOptions)
    }

    // ── AppDialog ─────────────────────────────────────────────────────────────

    @Test fun snapshot_app_dialog_default() {
        rule.setContent {
            AppTheme {
                AppDialog(
                    title = "Confirm action",
                    message = "Are you sure you want to proceed with this action?",
                    onDismiss = {}
                )
            }
        }
        rule
            .onNode(
                androidx.compose.ui.test
                    .isDialog()
            ).captureRoboImage("$SNAP_PATH/AppDialog_default.png", roborazziOptions = SnapshotOptions)
    }

    // ── AppPullToRefresh ──────────────────────────────────────────────────────

    @Test fun snapshot_pull_to_refresh_idle() {
        rule.setContent {
            AppTheme {
                AppPullToRefresh(isRefreshing = false, onRefresh = {}) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White)
                    )
                }
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppPullToRefresh_idle.png", roborazziOptions = SnapshotOptions)
    }

    // ── AppSnackbar ───────────────────────────────────────────────────────────

    @Test fun snapshot_app_snackbar() {
        rule.setContent {
            AppTheme {
                val hostState = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    hostState.showSnackbar("Success message")
                }
                AppSnackbarHost(hostState = hostState)
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppSnackbar.png", roborazziOptions = SnapshotOptions)
    }

    // ── PermissionButton ──────────────────────────────────────────────────────

    @Test fun snapshot_permission_button() {
        rule.setContent {
            AppTheme {
                PermissionButton(
                    title = "Access Camera",
                    permission = com.kmp.base.core.common.permission.AppPermission.CAMERA,
                    permissionManager = null,
                    onClicked = {}
                )
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/PermissionButton.png", roborazziOptions = SnapshotOptions)
    }

    // ── Shimmer ───────────────────────────────────────────────────────────────

    @Test fun snapshot_shimmer_loading() {
        rule.setContent {
            AppTheme {
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .shimmerLoading()
                )
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/Shimmer_loading.png", roborazziOptions = SnapshotOptions)
    }

    // ── SduiRenderer ──────────────────────────────────────────────────────────

    @Test fun snapshot_sdui_column_with_text_and_button() {
        val textJson = kotlinx.serialization.json.buildJsonObject {
            put("text", kotlinx.serialization.json.JsonPrimitive("Hello from Server!"))
        }
        val btnJson = kotlinx.serialization.json.buildJsonObject {
            put("label", kotlinx.serialization.json.JsonPrimitive("Click Me"))
        }
        val root = com.kmp.base.core.ui.sdui.SduiComponent(
            type = "column",
            children = listOf(
                com.kmp.base.core.ui.sdui
                    .SduiComponent(type = "text", props = textJson),
                com.kmp.base.core.ui.sdui
                    .SduiComponent(type = "button", props = btnJson)
            )
        )
        rule.setContent {
            AppTheme {
                com.kmp.base.core.ui.sdui
                    .SduiRenderer(component = root)
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/SduiRenderer_column.png", roborazziOptions = SnapshotOptions)
    }
}
