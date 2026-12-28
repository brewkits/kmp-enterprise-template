package com.kmp.base.platform

import androidx.compose.ui.window.DialogProperties

/**
 * A dialog that covers the whole screen, status bar and home indicator included, and that only
 * its own buttons close. By default a dialog stops at the safe area, and the screen underneath
 * shows through above and below it: not what a lock screen should do.
 */
expect fun fullScreenDialogProperties(): DialogProperties
