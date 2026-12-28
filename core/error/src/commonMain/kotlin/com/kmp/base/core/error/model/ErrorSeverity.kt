package com.kmp.base.core.error.model

import kotlinx.serialization.Serializable

/**
 * Error severity levels for UI presentation.
 * Determines how errors are displayed to the user.
 */
@Serializable
enum class ErrorSeverity {
    /** Snackbar (auto-dismiss in 3 seconds) */
    LOW,

    /** Dialog (dismissible with cancel button) */
    MEDIUM,

    /** Blocking dialog (non-dismissible, requires action) */
    HIGH,

    /** Full screen error / Force action (logout, app restart) */
    CRITICAL
}
