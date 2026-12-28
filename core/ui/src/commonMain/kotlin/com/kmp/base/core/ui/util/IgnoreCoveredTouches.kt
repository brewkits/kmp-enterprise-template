package com.kmp.base.core.ui.util

import androidx.compose.runtime.Composable

/**
 * Call inside a sheet or dialog that confirms something that matters. Android then drops touches
 * that pass through another app's window (tapjacking): what the user saw may not be what they
 * tapped. A sheet or dialog is a window of its own, so protecting the activity's does not cover
 * it. Nothing to do on iOS, where no app can draw over another.
 */
@Composable
expect fun IgnoreCoveredTouches()
