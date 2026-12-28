package com.kmp.base.core.ui.theme

import androidx.compose.ui.graphics.Color

// --- BrewKits Premium Palette (2026 Edition) ---

// Core Branded Colors
val BrewKitsPrimary = Color(0xFF4F46E5) // Indigo 600: white on it is 6.3:1
val BrewKitsPrimaryFocus = Color(0xFF4338CA)
val BrewKitsPrimaryOnDark = Color(0xFF818CF8) // Indigo 400, for dark backgrounds
val BrewKitsAccent = Color(0xFF047857) // Emerald 700
val BrewKitsSecondary = Color(0xFF7C3AED) // Violet 600
val BrewKitsError = Color(0xFFBE123C) // Rose 700

// Backgrounds - Light
val LightBgMain = Color(0xFFF8FAFC) // Slate 50
val LightBgSecondary = Color(0xFFF1F5F9) // Slate 100
val LightSurface = Color(0xFFFFFFFF)
val LightBorder = Color(0xFFE2E8F0) // Slate 200

// Backgrounds - Dark
val DarkBgMain = Color(0xFF0F172A) // Slate 900
val DarkBgSecondary = Color(0xFF1E293B) // Slate 800
val DarkSurface = Color(0xFF1E293B)
val DarkBorder = Color(0xFF334155) // Slate 700

// Text - Light
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF475569)
val LightTextTertiary = Color(0xFF5B6B82)

// Text - Dark
val DarkTextPrimary = Color(0xFFF8FAFC)
val DarkTextSecondary = Color(0xFFCBD5E1)
val DarkTextTertiary = Color(0xFF94A3B8)

// Utility Colors
val PositiveGlow = Color(0x4D10B981)
val NegativeGlow = Color(0x4DF43F5E)

// Legacy compatibility mappings (Refactoring these gradually)
val PrimaryColor = BrewKitsPrimary
val PrimaryColorFocus = BrewKitsPrimaryFocus
val PrimaryBackgroundColor = LightBgMain

val TextPrimaryColor = LightTextPrimary
val TextSecondaryColor = LightTextSecondary
val TextTertiaryColor = LightTextTertiary
val TextDisabledColor = Color(0x60323338)
val TextPlaceholder = Color(0xFFC8CCD2)
val TextOnDarkColor = Color(0xFFFFFFFF)
val TextOnLightColor = Color(0xFF263445)
val TextColorOnInvertColor = Color(0xFF323338)
val TextColorOnPrimaryColor = Color(0xFFFFFFFF)
val TextInputColor = Color(0xFFC8CCD2)

val UtilityDisabledColor = Color(0xFFAEB3BD)
val UtilityDisabledColorBackground = Color(0xFFDADCE0)
val UtilityDisabledColorBackgroundSecondary = Color(0xFFF0F2F5)
val UtilityPositiveColor = BrewKitsAccent
val UtilityPositiveColorFocus = Color(0xFF065F46)
val UtilityPositiveColorBackground = Color(0xFFD1FAE5)
val UtilityNegativeColor = BrewKitsError
val UtilityNegativeColorFocus = Color(0xFF9F1239)
val UtilityNegativeColorBackground = Color(0xFFFFE4E6)
val UtilityWarningColor = Color(0xFFB45309)
val UtilityWarningColorFocus = Color(0xFF92400E)
val UtilityWarningColorBackground = Color(0xFFFEF3C7)
val UtilityInfoColor = BrewKitsPrimary
val UtilityInfoColorFocus = BrewKitsPrimaryFocus
val UtilityInfoColorBackground = Color(0xFFE0E7FF)
val UtilityUiBorderColor = LightBorder
val UtilityLayoutBorderColor = Color(0xFFD0D4E4)
val UtilityPlaceHolderColor = Color(0xFF676779)
val UtilityIconColor = Color(0xFF676779)
val UtilityLinkColor = BrewKitsPrimary
val UtilityFixedDarkColor = Color(0xFF111111)
val UtilityFixedLightColor = Color(0xFF323338)

val BackgroundInvertedColorBackgroundColor = Color(0xFF323338)
val BackgroundPrimaryBackgroundHoverColor = Color(0x19676879)
val BackgroundSecondaryBackgroundColor = LightBgSecondary
val BackgroundAllGreyBackgroundColor = Color(0xFFF6F7FB)
val BackgroundUiBackgroundColor = Color(0xFFE7E9EF)
val BackgroundDisabledBackgroundColor = Color(0xFFECEDF5)
val BackgroundPrimarySurfaceColor = Color(0xFFECEFF8)
val BackgroundDarkColor = DarkBgMain

val SeverityPositiveColor = BrewKitsAccent
val SeverityPositiveColorHover = Color(0xFF059669)
val SeverityPositiveColorBackgroundColor = Color(0xFFE5F0EC)
val SeverityNegativeColor = BrewKitsError
val SeverityNegativeColorHoverColor = Color(0xFFC32840)
val SeverityNegativeColorSelectedColor = Color(0xFFF5E2E5)
val SeverityWarningColor = Color(0xFFFAC95F)
val SeverityWarningColorHoverColor = Color(0xFFF3BA5D)
val SeverityWarningColorSelectedColor = Color(0xFFF7EDCC)

val SurfacePrimaryBackgroundColor = LightSurface
val SurfaceSaleBackgroundColor = Color(0xFFF7F7F2)
val SurfaceBorderColor = LightBorder
val SurfaceDarkBorderColor = DarkBorder
val SurfaceButtonPrimaryColor = BrewKitsPrimary
val SurfaceButtonSecondaryColor = Color(0xFFEAEAEA)
val SurfaceDarkButtonSecondaryColor = Color(0xFF333333)
val SurfaceSubBackgroundColor = Color(0xFFF1F1F2)
val SurfaceDisabledColor = Color(0xFFDADCE0)

val ButtonPrimaryFocusColor = Color(0xFFFFFFFF)
val ButtonSecondaryFocusColor = Color(0xFF111827)

val ShadowBaseColor = Color(0x14000000)
val ShadowSmallColor = Color(0x14000000)

val Transparent = Color.Transparent

// Dark Theme Variants
val PrimaryDarkColor = BrewKitsPrimaryOnDark
val PrimaryColorFocusDark = BrewKitsPrimaryFocus

val TextSecondaryDarkColor = DarkTextSecondary
val TextTertiaryDarkColor = DarkTextTertiary
val TextDisabledDarkColor = Color(0xFF6B7280)
val TextPlaceholderDarkColor = Color(0xFF4B5563)

val UtilityPositiveDarkColor = Color(0xFF34D399)
val UtilityNegativeDarkColor = Color(0xFFFB7185)
val UtilityWarningDarkColor = Color(0xFFFFD54F)
val UtilityInfoDarkColor = BrewKitsPrimaryOnDark
val UtilityLinkDarkColor = BrewKitsPrimaryOnDark

val UtilityDisabledBackgroundDarkColor = Color(0xFF374151)
val UtilityPositiveBackgroundDarkColor = Color(0xFF064E3B)
val UtilityNegativeBackgroundDarkColor = Color(0xFF7F1D1D)
val UtilityWarningBackgroundDarkColor = Color(0xFF78350F)
val UtilityInfoBackgroundDarkColor = Color(0xFF1E3A8A)
val UtilityUiBorderDarkColor = DarkBorder
val UtilityLayoutBorderDarkColor = Color(0xFF4B5563)

val BackgroundSecondaryDarkColor = DarkBgSecondary
val BackgroundAllGreyDarkColor = Color(0xFF111827)
val BackgroundUiDarkColor = DarkBgMain
val BackgroundDisabledDarkColor = Color(0xFF1F2937)
val BackgroundPrimarySurfaceDarkColor = Color(0xFF1F2937)

val SurfaceSubBackgroundDarkColor = DarkBgSecondary
val SurfaceDisabledDarkColor = Color(0xFF374151)

val SeverityPositiveDarkColor = Color(0xFF34D399)
val SeverityNegativeDarkColor = Color(0xFFFB7185)
val SeverityWarningDarkColor = Color(0xFFFFD54F)

val SeverityPositiveBackgroundDarkColor = Color(0xFF064E3B)
val SeverityNegativeBackgroundDarkColor = Color(0xFF7F1D1D)
val SeverityWarningBackgroundDarkColor = Color(0xFF78350F)
