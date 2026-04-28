# =============================================================================
# feature:market:impl consumer ProGuard / R8 rules
# =============================================================================

-keep class com.kmp.base.feature.market.** extends com.kmp.base.core.common.mvi.BaseMviViewModel { *; }
-keep @kotlinx.serialization.Serializable class com.kmp.base.feature.market.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.kmp.base.feature.market.** { *; }
