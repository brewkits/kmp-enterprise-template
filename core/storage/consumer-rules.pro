# =============================================================================
# core:storage consumer ProGuard / R8 rules
# =============================================================================

# SecureStorage interface is injected via Koin — keep the contract.
-keep interface com.kmp.base.core.storage.SecureStorage { *; }
-keep class * implements com.kmp.base.core.storage.SecureStorage { *; }

# KVault accesses Android Keystore / iOS Keychain via JNI reflection paths;
# keep the full implementation to avoid runtime NoSuchMethodErrors.
-keep class com.kmp.base.core.storage.** { *; }
-keepclassmembers class com.kmp.base.core.storage.** { *; }
