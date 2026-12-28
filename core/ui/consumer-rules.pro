# =============================================================================
# core:ui consumer ProGuard / R8 rules
# =============================================================================

# Compose compiler generates stable group keys based on class names; renaming
# composable functions breaks recomposition skip logic (StrongSkipping mode).
-keepnames class com.kmp.base.core.ui.** { *; }

# AppTheme tokens — referenced by name in Compose tooling previews.
-keep class com.kmp.base.core.ui.theme.** { *; }
