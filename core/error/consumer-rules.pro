# =============================================================================
# core:error consumer ProGuard / R8 rules
# =============================================================================

# ErrorNormalizer interface and its implementations are injected by Koin and
# invoked generically — their method signatures must not be stripped.
-keep interface com.kmp.base.core.error.ErrorNormalizer { *; }
-keep class * implements com.kmp.base.core.error.ErrorNormalizer { *; }

# Rule-based strategy classes — loaded by configuration at runtime.
-keep class com.kmp.base.core.error.** { *; }
-keepclassmembers class com.kmp.base.core.error.** { *; }
