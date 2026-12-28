package com.kmp.base.core.ui.util

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

@Composable
actual fun IgnoreCoveredTouches() {
    val view = LocalView.current
    DisposableEffect(view) {
        // The window's root: Compose's own view does not apply this flag to what it contains.
        val protect = { view.rootView.filterTouchesWhenObscured = true }
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = protect()

            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        if (view.isAttachedToWindow) protect() else view.addOnAttachStateChangeListener(listener)
        onDispose { view.removeOnAttachStateChangeListener(listener) }
    }
}
