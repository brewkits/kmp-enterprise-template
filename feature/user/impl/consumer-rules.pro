# =============================================================================
# feature:user:impl consumer ProGuard / R8 rules
# =============================================================================

-keep class com.kmp.base.feature.user.** extends com.kmp.base.core.common.mvi.BaseMviViewModel { *; }
-keep @kotlinx.serialization.Serializable class com.kmp.base.feature.user.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.kmp.base.feature.user.** { *; }
