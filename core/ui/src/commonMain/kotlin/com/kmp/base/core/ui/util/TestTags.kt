package com.kmp.base.core.ui.util

import androidx.compose.ui.Modifier

/**
 * Makes `testTag`s inside this node visible to UI automation (Maestro, UI Automator) as
 * resource ids on Android. MainActivity does this for the activity's window; a bottom sheet or
 * dialog is a window of its own, so its content needs it again. No effect on iOS.
 */
expect fun Modifier.exposeTestTags(): Modifier
