# =============================================================================
# feature:login:impl consumer ProGuard / R8 rules
# =============================================================================

# LoginViewModel is injected by Koin — must not be renamed.
-keep class com.kmp.base.feature.login.** extends com.kmp.base.core.common.mvi.BaseMviViewModel { *; }

# AppTokenProvider is injected by Koin as the TokenProvider implementation.
-keep class com.kmp.base.feature.login.data.remote.AppTokenProvider { *; }

# Login request/response models are serialized via Kotlinx Serialization.
-keep @kotlinx.serialization.Serializable class com.kmp.base.feature.login.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.kmp.base.feature.login.** { *; }
