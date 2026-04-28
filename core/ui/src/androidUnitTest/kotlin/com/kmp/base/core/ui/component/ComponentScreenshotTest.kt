package com.kmp.base.core.ui.component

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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SNAP_PATH = "src/test/snapshots/images"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], packageName = "com.kmp.base.core.ui")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComponentScreenshotTest {

    @get:Rule val rule = createComposeRule()

    // ── PrimaryButton ─────────────────────────────────────────────────────────

    @Test fun snapshot_primary_button_enabled() {
        rule.setContent { AppTheme { PrimaryButton(title = "Submit", onClicked = {}) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/PrimaryButton_enabled.png")
    }

    @Test fun snapshot_primary_button_disabled() {
        rule.setContent { AppTheme { PrimaryButton(title = "Submit", onClicked = {}, enabled = false) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/PrimaryButton_disabled.png")
    }

    @Test fun snapshot_primary_button_loading() {
        rule.setContent { AppTheme { PrimaryButton(title = "Submit", onClicked = {}, isLoading = true) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/PrimaryButton_loading.png")
    }

    // ── AppChip ───────────────────────────────────────────────────────────────

    @Test fun snapshot_app_chip_unselected() {
        rule.setContent { AppTheme { AppFilterChip(label = "Chip", selected = false, onToggle = {}) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppChip_unselected.png")
    }

    @Test fun snapshot_app_chip_selected() {
        rule.setContent { AppTheme { AppFilterChip(label = "Chip", selected = true, onToggle = {}) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppChip_selected.png")
    }

    // ── AppBadge ──────────────────────────────────────────────────────────────

    @Test fun snapshot_app_badge_with_count() {
        rule.setContent { AppTheme { AppBadge(count = 5) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.Close, null) } } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppBadge_count.png")
    }

    @Test fun snapshot_app_badge_overflow() {
        rule.setContent { AppTheme { AppBadge(count = 999) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.Close, null) } } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppBadge_overflow.png")
    }

    // ── EmptyState ────────────────────────────────────────────────────────────

    @Test fun snapshot_empty_state_default() {
        rule.setContent { AppTheme { EmptyState(title = "No data available") } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/EmptyState_default.png")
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
        rule.onRoot().captureRoboImage("$SNAP_PATH/EmptyState_with_action.png")
    }

    // ── ErrorState ────────────────────────────────────────────────────────────

    @Test fun snapshot_error_state_default() {
        rule.setContent { AppTheme { ErrorState(title = "Something went wrong") } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/ErrorState_default.png")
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
        rule.onRoot().captureRoboImage("$SNAP_PATH/ErrorState_with_retry.png")
    }

    // ── LoadingOverlay ────────────────────────────────────────────────────────

    @Test fun snapshot_loading_overlay_visible() {
        rule.setContent { AppTheme { LoadingOverlay(visible = true) } }
        rule.onRoot().captureRoboImage("$SNAP_PATH/LoadingOverlay_visible.png")
    }

    // ── AppSearchBar ──────────────────────────────────────────────────────────

    @Test fun snapshot_search_bar_empty() {
        rule.setContent {
            AppTheme {
                AppSearchBar(query = "", onQueryChange = {}, placeholder = "Search...")
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppSearchBar_empty.png")
    }

    @Test fun snapshot_search_bar_with_text() {
        rule.setContent {
            AppTheme {
                AppSearchBar(query = "bitcoin", onQueryChange = {}, placeholder = "Search...")
            }
        }
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppSearchBar_with_text.png")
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
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppTabRow_first_selected.png")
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
        rule.onRoot().captureRoboImage("$SNAP_PATH/AppTabRow_middle_selected.png")
    }
}
