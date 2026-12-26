package com.kmp.base.feature.wallet.presentation

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.isRoot

/**
 * Every clickable element must have something a screen reader can announce: text or a content
 * description (WCAG 1.1.1, 4.1.2). Checked on the merged semantics tree, which is what TalkBack
 * reads and what Robolectric renders faithfully.
 *
 * Not covered here: touch target size (Compose widens the pointer area of any element smaller
 * than 48 dp by itself) and colour contrast (needs pixels: screenshot or device tests).
 *
 * Returns one line per violation; empty when the screen passes.
 */
fun ComposeContentTestRule.accessibilityViolations(): List<String> {
    // Every window counts: a bottom sheet or dialog is a root of its own.
    return onAllNodes(isRoot())
        .fetchSemanticsNodes()
        .flatMap { it.flatten() }
        .filter { it.config.getOrNull(SemanticsActions.OnClick) != null }
        .filter { node ->
            val text = node.config
                .getOrNull(SemanticsProperties.Text)
                ?.joinToString("")
                .orEmpty()
            val description = node.config
                .getOrNull(SemanticsProperties.ContentDescription)
                ?.joinToString("")
                .orEmpty()
            (text + description).isBlank()
        }.map { node -> "clickable node ${node.id} at ${node.boundsInRoot} has no label for screen readers" }
}

private fun SemanticsNode.flatten(): List<SemanticsNode> = listOf(this) + children.flatMap { it.flatten() }
