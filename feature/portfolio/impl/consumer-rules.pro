# =============================================================================
# feature:portfolio:impl consumer ProGuard / R8 rules
# =============================================================================

-keep class com.kmp.base.feature.portfolio.** extends com.kmp.base.core.common.mvi.BaseMviViewModel { *; }
-keep @kotlinx.serialization.Serializable class com.kmp.base.feature.portfolio.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.kmp.base.feature.portfolio.** { *; }
