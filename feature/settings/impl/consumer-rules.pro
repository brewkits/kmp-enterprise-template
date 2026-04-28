# =============================================================================
# feature:settings:impl consumer ProGuard / R8 rules
# =============================================================================

-keep class com.kmp.base.feature.settings.** extends com.kmp.base.core.common.mvi.BaseMviViewModel { *; }
-keep @kotlinx.serialization.Serializable class com.kmp.base.feature.settings.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.kmp.base.feature.settings.** { *; }

# AppTheme / AppLanguage enums are stored in SharedPreferences by ordinal name.
-keepclassmembers enum com.kmp.base.feature.settings.data.model.AppTheme { *; }
-keepclassmembers enum com.kmp.base.feature.settings.data.model.AppLanguage { *; }
