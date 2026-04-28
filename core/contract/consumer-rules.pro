# =============================================================================
# core:contract consumer ProGuard / R8 rules
# =============================================================================

# ApiError and sub-types are serialized over module boundaries and matched by
# error-normalizer rules — their class names must survive renaming.
-keep class com.kmp.base.core.contract.** { *; }
-keepclassmembers class com.kmp.base.core.contract.** { *; }
-keepclassmembers enum com.kmp.base.core.contract.ErrorSeverity { *; }
-keepclassmembers enum com.kmp.base.core.contract.ErrorAction { *; }
