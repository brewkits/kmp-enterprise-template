package com.kmp.base.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * Extension properties for AppTheme.typography to allow for easy color overrides
 * while maintaining the Single Source of Truth for typography.
 */

val TextStyle.primaryColor: TextStyle
    @Composable @ReadOnlyComposable
    get() = copy(color = AppTheme.colors.primary)
val TextStyle.onDarkColor: TextStyle
    @Composable @ReadOnlyComposable
    get() = copy(color = AppTheme.colors.textOnDark)
val TextStyle.severityNegativeColor: TextStyle
    @Composable @ReadOnlyComposable
    get() = copy(color = AppTheme.colors.utilityNegative)
val TextStyle.textSecondaryColor: TextStyle
    @Composable @ReadOnlyComposable
    get() = copy(color = AppTheme.colors.textSecondary)
val TextStyle.tertiaryColor: TextStyle
    @Composable @ReadOnlyComposable
    get() = copy(color = AppTheme.colors.textTertiary)
val TextStyle.placeHolder: TextStyle
    @Composable @ReadOnlyComposable
    get() = copy(color = AppTheme.colors.textPlaceholder)
val TextStyle.utilityDisableColor: TextStyle
    @Composable @ReadOnlyComposable
    get() = copy(color = AppTheme.colors.utilityDisabled)
val TextStyle.textDisabledTextColor: TextStyle
    @Composable @ReadOnlyComposable
    get() = copy(color = AppTheme.colors.textDisabled)

// Helper extensions for weight overrides if needed
val TextStyle.light: TextStyle get() = copy(fontWeight = FontWeight.W300)
val TextStyle.normal: TextStyle get() = copy(fontWeight = FontWeight.W400)
val TextStyle.medium: TextStyle get() = copy(fontWeight = FontWeight.W500)
val TextStyle.semibold: TextStyle get() = copy(fontWeight = FontWeight.W600)
val TextStyle.bold: TextStyle get() = copy(fontWeight = FontWeight.W700)
