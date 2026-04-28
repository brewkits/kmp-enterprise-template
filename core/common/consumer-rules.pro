# =============================================================================
# core:common consumer ProGuard / R8 rules
# Propagated automatically to every app that depends on this library.
# =============================================================================

# MVI engine — BaseMviViewModel subclasses are resolved by Koin at runtime.
# Renaming them causes NoClassDefFoundError on startup.
-keep class * extends com.kmp.base.core.common.mvi.BaseMviViewModel { *; }
-keep interface com.kmp.base.core.common.mvi.MviContainer { *; }
-keep interface com.kmp.base.core.common.mvi.Clearable { *; }

# Relay — used as a one-shot event bus; its type is referenced generically.
-keep class com.kmp.base.core.common.util.Relay { *; }

# Security classes — DeviceAttestor subclasses are instantiated reflectively by Koin.
-keep class * extends com.kmp.base.core.common.security.DeviceAttestor { *; }
-keep class com.kmp.base.core.common.security.AttestationResult { *; }
-keep class com.kmp.base.core.common.security.AttestationResult$* { *; }
-keep class * extends com.kmp.base.core.common.security.SecurityChecker { *; }
-keepclassmembers enum com.kmp.base.core.common.security.SecurityThreat { *; }

# ConnectivityObserver — platform implementations resolved by Koin.
-keep interface com.kmp.base.core.common.util.ConnectivityObserver { *; }
-keep class * implements com.kmp.base.core.common.util.ConnectivityObserver { *; }

# SyncWorker — loaded by name in WorkManager-like scheduling.
-keep class com.kmp.base.core.common.sync.SyncWorker { *; }
